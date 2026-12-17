package com.luachsport.tirs;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattServer;
import android.bluetooth.BluetoothGattServerCallback;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.ParcelUuid;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Bluetooth side. Every phone at once:
 *  - announces itself (BLE advertising): "a Tir's phone of network X, node N, holding state D",
 *  - listens for others (BLE scan, a few seconds every half minute),
 *  - runs a small GATT server that other phones connect to,
 *  - connects to a phone it sees whose state differs from its own, and runs one Sync with it.
 * Phones that can't announce (some old ones) still find and connect to the others.
 * Everything runs on the mesh thread (Mesh.h); Bluetooth callbacks only hand over to it.
 */
@SuppressWarnings({ "MissingPermission", "deprecation" })
final class Ble {
    static final UUID SERVICE = UUID.fromString("7d2a0001-5c3e-4b8a-9a1f-2f1b7e0c71a5");
    static final UUID IN = UUID.fromString("7d2a0002-5c3e-4b8a-9a1f-2f1b7e0c71a5");
    static final UUID OUT = UUID.fromString("7d2a0003-5c3e-4b8a-9a1f-2f1b7e0c71a5");
    static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static final int MANUF = 0x0F7E;
    private static final long SCAN_ON = 10_000, SCAN_OFF = 20_000, SESSION_MAX = 120_000, RESYNC = 20_000, RESYNC_BLIND = 60_000;

    private final Mesh m;
    private final Context ctx;
    private final byte[] nodeId = U.rnd(4);
    private final String node = U.hex(nodeId, 4);
    private BluetoothManager bm;
    private BluetoothAdapter ad;
    private BluetoothLeAdvertiser adv;
    private BluetoothLeScanner scanner;
    private BluetoothGattServer server;
    private BluetoothGattCharacteristic outChar;
    private boolean running, scanning, advertising;
    private int gen = 0;
    private byte[] advDigest;
    private int advVersion;
    private BroadcastReceiver btState;

    private final Map<String, Long> lastSync = new HashMap<>();
    private final Map<String, Peer> serverPeers = new HashMap<>();
    private final ArrayDeque<Object[]> notifyQ = new ArrayDeque<>();
    private boolean notifying;
    private long notifyStarted;
    private Client client;

    Ble(Mesh m) {
        this.m = m;
        this.ctx = m.ctx;
    }

    // ---------- start / stop ----------
    void start() {
        if (running) return;
        if (!Phone.blePermsOk(ctx)) { m.status = "perms"; m.changed(); return; }
        bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        ad = bm == null ? null : bm.getAdapter();
        if (ad == null) { m.status = "nobt"; m.changed(); return; }
        if (btState == null) {
            btState = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
                    if (s == BluetoothAdapter.STATE_ON) m.h.post(() -> { if (!running && m.joined() && m.wantsRunning()) start(); });
                    if (s == BluetoothAdapter.STATE_TURNING_OFF || s == BluetoothAdapter.STATE_OFF) m.h.post(() -> { teardown(); m.status = "btoff"; m.changed(); });
                }
            };
            ctx.registerReceiver(btState, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
        }
        if (!ad.isEnabled()) { m.status = "btoff"; m.changed(); return; }
        running = true;
        m.status = "on";
        try { openServer(); } catch (Exception e) { android.util.Log.w("Tirs", "server", e); }
        advertise();
        scanCycle(gen);
        m.h.postDelayed(watchdog, 5_000);
        m.changed();
    }

    void stop() {
        if (btState != null) { try { ctx.unregisterReceiver(btState); } catch (Exception ignored) { } btState = null; }
        teardown();
    }

    private void teardown() {
        running = false;
        gen++;
        m.h.removeCallbacks(watchdog);
        m.h.removeCallbacks(readvertise);
        try { if (scanning && scanner != null) scanner.stopScan(scanCb); } catch (Exception ignored) { }
        scanning = false;
        try { if (advertising && adv != null) adv.stopAdvertising(advCb); } catch (Exception ignored) { }
        advertising = false;
        if (client != null) client.end(false, "stop");
        client = null;
        for (Peer p : new ArrayList<>(serverPeers.values())) { if (p.sync != null) p.sync.stop(false, "stop"); }
        serverPeers.clear();
        notifyQ.clear();
        notifying = false;
        try { if (server != null) server.close(); } catch (Exception ignored) { }
        server = null;
    }

    /** Checks stuck sessions and notifications every few seconds. */
    private final Runnable watchdog = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long now = System.currentTimeMillis();
            if (client != null && now - client.started > SESSION_MAX) client.end(false, "timeout");
            for (Peer p : new ArrayList<>(serverPeers.values())) {
                if (now - p.started > SESSION_MAX) { try { server.cancelConnection(p.dev); } catch (Exception ignored) { } drop(p.dev.getAddress()); }
            }
            if (notifying && now - notifyStarted > 3_000) { notifying = false; notifyNext(); }
            m.h.postDelayed(this, 5_000);
        }
    };

    // ---------- announcing ----------
    private byte[] advPayload(byte[] digest) {
        byte[] p = new byte[14];
        System.arraycopy(m.node.net.tag, 0, p, 0, 4);
        System.arraycopy(nodeId, 0, p, 4, 4);
        System.arraycopy(digest, 0, p, 8, 4);
        p[12] = (byte) (advVersion >> 8);
        p[13] = (byte) advVersion;
        return p;
    }

    private void advertise() {
        if (!running || m.node == null) return;
        adv = ad.getBluetoothLeAdvertiser();
        if (adv == null || (Build.VERSION.SDK_INT < 26 && !ad.isMultipleAdvertisementSupported())) {
            m.canAdvertise = false;
            return;
        }
        try { if (advertising) adv.stopAdvertising(advCb); } catch (Exception ignored) { }
        advDigest = m.node.store.digest();
        advVersion = Math.min(0xFFFF, m.updater.files.bestVersion());
        AdvertiseSettings s = new AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true).setTimeout(0).build();
        AdvertiseData d = new AdvertiseData.Builder().addServiceUuid(new ParcelUuid(SERVICE)).setIncludeDeviceName(false).setIncludeTxPowerLevel(false).build();
        AdvertiseData sr = new AdvertiseData.Builder().addManufacturerData(MANUF, advPayload(advDigest)).setIncludeDeviceName(false).setIncludeTxPowerLevel(false).build();
        try { adv.startAdvertising(s, d, sr, advCb); advertising = true; } catch (Exception e) { advertising = false; m.canAdvertise = false; }
    }

    private final AdvertiseCallback advCb = new AdvertiseCallback() {
        @Override public void onStartSuccess(AdvertiseSettings s) { m.canAdvertise = true; }
        @Override public void onStartFailure(int code) {
            m.h.post(() -> {
                advertising = false;
                if (code == ADVERTISE_FAILED_FEATURE_UNSUPPORTED) m.canAdvertise = false;
                else if (code != ADVERTISE_FAILED_ALREADY_STARTED && running) m.h.postDelayed(Ble.this::advertise, 10_000);
                m.changed();
            });
        }
    };

    /** The store changed: announce the new state (a little later, so a burst of changes is one restart). */
    void digestMaybeChanged() {
        m.h.post(() -> {
            if (!running || m.node == null || !m.canAdvertise) return;
            if (advDigest != null && Arrays.equals(advDigest, m.node.store.digest()) && advVersion == Math.min(0xFFFF, m.updater.files.bestVersion())) return;
            m.h.removeCallbacks(readvertise);
            m.h.postDelayed(readvertise, 1_500);
        });
    }

    private final Runnable readvertise = this::advertise;

    // ---------- looking for others ----------
    private void scanCycle(int g) {
        if (!running || g != gen) return;
        scanner = ad.getBluetoothLeScanner();
        if (scanner == null) { m.h.postDelayed(() -> scanCycle(g), SCAN_OFF); return; }
        try {
            List<ScanFilter> f = new ArrayList<>();
            f.add(new ScanFilter.Builder().setServiceUuid(new ParcelUuid(SERVICE)).build());
            ScanSettings ss = new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build();
            scanner.startScan(f, ss, scanCb);
            scanning = true;
        } catch (Exception e) { scanning = false; android.util.Log.w("Tirs", "scan", e); }
        m.h.postDelayed(() -> {
            if (g != gen) return;
            try { if (scanning) scanner.stopScan(scanCb); } catch (Exception ignored) { }
            scanning = false;
            m.h.postDelayed(() -> scanCycle(g), client == null ? SCAN_OFF : SCAN_OFF / 2);
        }, SCAN_ON);
    }

    private final ScanCallback scanCb = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult r) { m.h.post(() -> seen(r)); }
        @Override public void onBatchScanResults(List<ScanResult> rs) { for (ScanResult r : rs) m.h.post(() -> seen(r)); }
        @Override public void onScanFailed(int code) { m.h.post(() -> scanning = false); }
    };

    private void seen(ScanResult r) {
        if (!running || m.node == null) return;
        ScanRecord rec = r.getScanRecord();
        byte[] p = rec == null ? null : rec.getManufacturerSpecificData(MANUF);
        String peerNode;
        byte[] digest = null;
        int peerVersion = -1;
        if (p != null && p.length >= 12) {
            if (!Arrays.equals(Arrays.copyOfRange(p, 0, 4), m.node.net.tag)) return; // another network
            peerNode = U.hex(Arrays.copyOfRange(p, 4, 8), 4);
            digest = Arrays.copyOfRange(p, 8, 12);
            if (p.length >= 14) peerVersion = (p[12] & 0xFF) << 8 | (p[13] & 0xFF);
            if (peerNode.equals(node)) return;
        } else peerNode = "?" + r.getDevice().getAddress(); // the answer with the details didn't arrive: try now and then
        if (digest != null) synchronized (m.near) { m.near.put(peerNode, System.currentTimeMillis()); }
        if (client != null) return;
        int myVersion = Math.min(0xFFFF, m.updater.files.bestVersion());
        boolean differs = digest == null || !Arrays.equals(digest, m.node.store.digest()) || (peerVersion >= 0 && peerVersion != myVersion);
        Long last = lastSync.get(peerNode);
        long wait = digest == null ? RESYNC_BLIND : RESYNC;
        if (!differs || (last != null && System.currentTimeMillis() - last < wait)) return;
        lastSync.put(peerNode, System.currentTimeMillis());
        client = new Client(r.getDevice(), peerNode);
        client.connect();
    }

    // ---------- this phone connects to another (it starts the Sync) ----------
    private final class Client extends BluetoothGattCallback {
        final BluetoothDevice dev;
        final String peerNode;
        final long started = System.currentTimeMillis();
        final ArrayDeque<byte[]> q = new ArrayDeque<>();
        final Chunks.Joiner join = new Chunks.Joiner();
        BluetoothGatt g;
        BluetoothGattCharacteristic in;
        Sync sync;
        int mtu = 23;
        boolean writing, discovered, over;

        Client(BluetoothDevice d, String peerNode) { dev = d; this.peerNode = peerNode; }

        void connect() {
            try {
                g = Build.VERSION.SDK_INT >= 23 ? dev.connectGatt(ctx, false, this, BluetoothDevice.TRANSPORT_LE) : dev.connectGatt(ctx, false, this);
            } catch (Exception e) { end(false, "connect"); return; }
            m.h.postDelayed(() -> { if (!over && sync == null) end(false, "slow connect"); }, 15_000);
        }

        @Override public void onConnectionStateChange(BluetoothGatt gatt, int status, int state) {
            m.h.post(() -> {
                if (over) return;
                if (state == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    if (!gatt.requestMtu(517)) discover();
                    else m.h.postDelayed(() -> { if (!discovered) discover(); }, 2_500); // some phones never answer
                } else end(sync != null && sync.isOver(), "disconnected " + status);
            });
        }

        @Override public void onMtuChanged(BluetoothGatt gatt, int newMtu, int status) {
            m.h.post(() -> { if (status == BluetoothGatt.GATT_SUCCESS) mtu = newMtu; if (!discovered) discover(); });
        }

        void discover() {
            if (over || discovered) return;
            discovered = true;
            if (!g.discoverServices()) end(false, "discover");
        }

        @Override public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            m.h.post(() -> {
                if (over) return;
                BluetoothGattService s = gatt.getService(SERVICE);
                if (status != BluetoothGatt.GATT_SUCCESS || s == null) { end(false, "no service"); return; }
                in = s.getCharacteristic(IN);
                BluetoothGattCharacteristic out = s.getCharacteristic(OUT);
                if (in == null || out == null) { end(false, "no chars"); return; }
                gatt.setCharacteristicNotification(out, true);
                BluetoothGattDescriptor d = out.getDescriptor(CCCD);
                if (d == null) { end(false, "no cccd"); return; }
                d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                if (!gatt.writeDescriptor(d)) end(false, "subscribe");
            });
        }

        @Override public void onDescriptorWrite(BluetoothGatt gatt, BluetoothGattDescriptor d, int status) {
            m.h.post(() -> {
                if (over || sync != null) return;
                if (status != BluetoothGatt.GATT_SUCCESS) { end(false, "subscribe " + status); return; }
                sync = new Sync(m.node.store, m.node.id(), node, true, new Sync.Out() {
                    @Override public void send(byte[] msg) { q.addAll(Chunks.split(msg, mtu - 3)); writeNext(); }
                    @Override public void finished(boolean ok, String why) { m.synced(sync.peerUser, ok, why); m.h.postDelayed(() -> end(ok, why), 300); }
                }, m::arrived).withUpdates(m.updater.files);
                sync.start();
            });
        }

        void writeNext() {
            if (over || writing || q.isEmpty()) return;
            byte[] c = q.peek();
            in.setValue(c);
            in.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            if (g.writeCharacteristic(in)) { writing = true; q.poll(); }
            else m.h.postDelayed(this::writeNext, 40); // busy: try again in a moment
        }

        @Override public void onCharacteristicWrite(BluetoothGatt gatt, BluetoothGattCharacteristic c, int status) {
            m.h.post(() -> {
                writing = false;
                if (status != BluetoothGatt.GATT_SUCCESS) { end(false, "write " + status); return; }
                writeNext();
            });
        }

        @Override public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic c) {
            byte[] v = c.getValue();
            if (v != null) piece(v.clone());
        }

        @Override public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic c, byte[] value) {
            if (value != null) piece(value.clone());
        }

        void piece(byte[] v) {
            m.h.post(() -> {
                if (over || sync == null) return;
                try {
                    byte[] whole = join.feed(v);
                    if (whole != null) sync.onMessage(whole);
                } catch (Exception e) { end(false, "too big"); }
            });
        }

        void end(boolean ok, String why) {
            if (over) return;
            over = true;
            if (sync != null && !sync.isOver()) sync.stop(false, why);
            try { if (g != null) { g.disconnect(); g.close(); } } catch (Exception ignored) { }
            if (client == this) client = null;
            if (ok) lastSync.put(peerNode, System.currentTimeMillis());
            else if (sync == null) lastSync.put(peerNode, System.currentTimeMillis() - RESYNC + 8_000); // retry soon, not at once
        }
    }

    // ---------- other phones connect to this one ----------
    private static final class Peer {
        final BluetoothDevice dev;
        final long started = System.currentTimeMillis();
        final Chunks.Joiner join = new Chunks.Joiner();
        int mtu = 23;
        Sync sync;
        Peer(BluetoothDevice d) { dev = d; }
    }

    private void openServer() {
        server = bm.openGattServer(ctx, serverCb);
        if (server == null) return;
        BluetoothGattService s = new BluetoothGattService(SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY);
        BluetoothGattCharacteristic in = new BluetoothGattCharacteristic(IN,
            BluetoothGattCharacteristic.PROPERTY_WRITE, BluetoothGattCharacteristic.PERMISSION_WRITE);
        outChar = new BluetoothGattCharacteristic(OUT,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY | BluetoothGattCharacteristic.PROPERTY_READ, BluetoothGattCharacteristic.PERMISSION_READ);
        outChar.addDescriptor(new BluetoothGattDescriptor(CCCD, BluetoothGattDescriptor.PERMISSION_READ | BluetoothGattDescriptor.PERMISSION_WRITE));
        s.addCharacteristic(in);
        s.addCharacteristic(outChar);
        server.addService(s);
    }

    private void drop(String addr) {
        Peer p = serverPeers.remove(addr);
        if (p != null && p.sync != null && !p.sync.isOver()) p.sync.stop(false, "gone");
        for (java.util.Iterator<Object[]> it = notifyQ.iterator(); it.hasNext(); ) {
            if (((BluetoothDevice) it.next()[0]).getAddress().equals(addr)) it.remove();
        }
    }

    private Peer peer(BluetoothDevice d) {
        Peer p = serverPeers.get(d.getAddress());
        if (p == null) { p = new Peer(d); serverPeers.put(d.getAddress(), p); }
        return p;
    }

    private final BluetoothGattServerCallback serverCb = new BluetoothGattServerCallback() {
        @Override public void onConnectionStateChange(BluetoothDevice d, int status, int state) {
            m.h.post(() -> {
                if (state == BluetoothProfile.STATE_CONNECTED) peer(d);
                else if (state == BluetoothProfile.STATE_DISCONNECTED) drop(d.getAddress());
            });
        }

        @Override public void onMtuChanged(BluetoothDevice d, int mtu) { m.h.post(() -> peer(d).mtu = mtu); }

        @Override public void onDescriptorWriteRequest(BluetoothDevice d, int req, BluetoothGattDescriptor desc, boolean prepared, boolean needsReply, int offset, byte[] value) {
            if (needsReply) respond(d, req, null);
            m.h.post(() -> {
                if (!running || m.node == null) return;
                Peer p = peer(d);
                if (p.sync != null) return;
                p.sync = new Sync(m.node.store, m.node.id(), node, false, new Sync.Out() {
                    @Override public void send(byte[] msg) {
                        for (byte[] c : Chunks.split(msg, p.mtu - 3)) notifyQ.add(new Object[] { d, c });
                        notifyNext();
                    }
                    @Override public void finished(boolean ok, String why) { m.synced(p.sync.peerUser, ok, why); }
                }, m::arrived).withUpdates(m.updater.files);
            });
        }

        @Override public void onCharacteristicWriteRequest(BluetoothDevice d, int req, BluetoothGattCharacteristic c, boolean prepared, boolean needsReply, int offset, byte[] value) {
            if (needsReply) respond(d, req, null);
            byte[] v = value == null ? null : value.clone();
            m.h.post(() -> {
                Peer p = serverPeers.get(d.getAddress());
                if (p == null || p.sync == null || v == null) return;
                try {
                    byte[] whole = p.join.feed(v);
                    if (whole != null) p.sync.onMessage(whole);
                } catch (Exception e) { p.sync.stop(false, "too big"); try { server.cancelConnection(d); } catch (Exception ignored) { } }
            });
        }

        @Override public void onCharacteristicReadRequest(BluetoothDevice d, int req, int offset, BluetoothGattCharacteristic c) { respond(d, req, new byte[0]); }

        @Override public void onDescriptorReadRequest(BluetoothDevice d, int req, int offset, BluetoothGattDescriptor desc) { respond(d, req, new byte[] { 0, 0 }); }

        @Override public void onNotificationSent(BluetoothDevice d, int status) { m.h.post(() -> { notifying = false; notifyNext(); }); }
    };

    private void respond(BluetoothDevice d, int req, byte[] value) {
        try { if (server != null) server.sendResponse(d, req, BluetoothGatt.GATT_SUCCESS, 0, value); } catch (Exception ignored) { }
    }

    /** One notification at a time for all connected phones (they share one characteristic). */
    private void notifyNext() {
        if (notifying || notifyQ.isEmpty() || server == null) return;
        Object[] o = notifyQ.peek();
        BluetoothDevice d = (BluetoothDevice) o[0];
        byte[] v = (byte[]) o[1];
        if (!serverPeers.containsKey(d.getAddress())) { notifyQ.poll(); notifyNext(); return; }
        boolean ok;
        try {
            if (Build.VERSION.SDK_INT >= 33) ok = server.notifyCharacteristicChanged(d, outChar, false, v) == 0;
            else { outChar.setValue(v); ok = server.notifyCharacteristicChanged(d, outChar, false); }
        } catch (Exception e) { ok = false; }
        if (ok) { notifyQ.poll(); notifying = true; notifyStarted = System.currentTimeMillis(); }
        else m.h.postDelayed(this::notifyNext, 40);
    }
}

package com.luachsport.tirs;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Small helpers shared by the whole mesh: hashes, random bytes, Base64, hex, AES-GCM and HMAC. Plain Java (tested on a PC). */
final class U {
    private U() { }

    static final SecureRandom RND = new SecureRandom();

    static byte[] utf(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    static String str(byte[] b) { return new String(b, StandardCharsets.UTF_8); }

    static byte[] rnd(int n) { byte[] b = new byte[n]; RND.nextBytes(b); return b; }

    static byte[] sha(byte[]... parts) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            for (byte[] p : parts) { d.update(p); d.update((byte) 0x1F); }
            return d.digest();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    static byte[] hmac(byte[] key, byte[]... parts) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(key, "HmacSHA256"));
            for (byte[] p : parts) { m.update(p); m.update((byte) 0x1F); }
            return m.doFinal();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** Compares without leaking how many bytes matched. */
    static boolean same(byte[] a, byte[] b) {
        if (a == null || b == null || a.length != b.length) return false;
        int r = 0;
        for (int i = 0; i < a.length; i++) r |= a[i] ^ b[i];
        return r == 0;
    }

    static String hex(byte[] b, int n) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Math.min(n, b.length); i++) s.append(String.format("%02x", b[i] & 0xFF));
        return s.toString();
    }

    static byte[] unhex(String h) {
        byte[] b = new byte[h.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16);
        return b;
    }

    // ---------- AES-256-GCM: 12-byte nonce in front of the ciphertext ----------
    static byte[] seal(byte[] key, byte[] plain) {
        try {
            byte[] iv = rnd(12);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(plain);
            byte[] out = new byte[12 + ct.length];
            System.arraycopy(iv, 0, out, 0, 12);
            System.arraycopy(ct, 0, out, 12, ct.length);
            return out;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** null when the key is wrong or the data was changed. */
    static byte[] open(byte[] key, byte[] data) {
        if (data == null || data.length < 28) return null;
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, data, 0, 12));
            return c.doFinal(data, 12, data.length - 12);
        } catch (Exception e) { return null; }
    }

    // ---------- Base64 (java.util.Base64 only exists from Android 8) ----------
    private static final char[] A = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();
    private static final int[] R = new int[128];
    static {
        java.util.Arrays.fill(R, -1);
        for (int i = 0; i < A.length; i++) R[A[i]] = i;
    }

    static String b64(byte[] b) {
        StringBuilder s = new StringBuilder((b.length + 2) / 3 * 4);
        for (int i = 0; i < b.length; i += 3) {
            int n = (b[i] & 0xFF) << 16 | (i + 1 < b.length ? (b[i + 1] & 0xFF) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 0xFF : 0);
            s.append(A[n >> 18 & 63]).append(A[n >> 12 & 63]);
            s.append(i + 1 < b.length ? A[n >> 6 & 63] : '=');
            s.append(i + 2 < b.length ? A[n & 63] : '=');
        }
        return s.toString();
    }

    /** null for anything that isn't valid Base64. */
    static byte[] unb64(String s) {
        if (s == null) return null;
        int len = s.length();
        while (len > 0 && s.charAt(len - 1) == '=') len--;
        if ((len % 4) == 1) return null;
        byte[] out = new byte[len * 3 / 4];
        int bits = 0, acc = 0, o = 0;
        for (int i = 0; i < len; i++) {
            char ch = s.charAt(i);
            int v = ch < 128 ? R[ch] : -1;
            if (v < 0) return null;
            acc = acc << 6 | v;
            bits += 6;
            if (bits >= 8) { bits -= 8; out[o++] = (byte) (acc >> bits); }
        }
        return o == out.length ? out : java.util.Arrays.copyOf(out, o);
    }
}

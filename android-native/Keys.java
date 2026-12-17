package com.luachsport.tirs;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.KeyAgreement;

/**
 * A user's identity: an EC P-256 key pair made on the phone the first time. The user id is a hash of the public key,
 * so nobody can post in someone else's name (every message is signed). Private messages are encrypted with a key
 * that only the two people share (ECDH).
 */
final class Keys {
    final PrivateKey priv;
    final PublicKey pub;
    final byte[] pubDer;
    final String id;
    private final Map<String, byte[]> dmCache = new HashMap<>();

    private Keys(PrivateKey priv, PublicKey pub) {
        this.priv = priv;
        this.pub = pub;
        this.pubDer = pub.getEncoded();
        this.id = idOf(pubDer);
    }

    static Keys create() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
            g.initialize(new ECGenParameterSpec("secp256r1"), U.RND);
            KeyPair kp = g.generateKeyPair();
            return new Keys(kp.getPrivate(), kp.getPublic());
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    static Keys load(String privB64, String pubB64) {
        try {
            KeyFactory f = KeyFactory.getInstance("EC");
            PrivateKey pr = f.generatePrivate(new PKCS8EncodedKeySpec(U.unb64(privB64)));
            PublicKey pu = f.generatePublic(new X509EncodedKeySpec(U.unb64(pubB64)));
            return new Keys(pr, pu);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    String privB64() { return U.b64(priv.getEncoded()); }

    String pubB64() { return U.b64(pubDer); }

    static String idOf(byte[] pubDer) { return U.hex(U.sha(U.utf("tirs-id"), pubDer), 16); }

    static PublicKey pubFrom(byte[] der) {
        try { return KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(der)); } catch (Exception e) { return null; }
    }

    byte[] sign(byte[] data) {
        try {
            Signature s = Signature.getInstance("SHA256withECDSA");
            s.initSign(priv);
            s.update(data);
            return s.sign();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    static boolean verify(byte[] pubDer, byte[] data, byte[] sig) {
        if (pubDer == null || sig == null) return false;
        try {
            PublicKey k = pubFrom(pubDer);
            if (k == null) return false;
            Signature s = Signature.getInstance("SHA256withECDSA");
            s.initVerify(k);
            s.update(data);
            return s.verify(sig);
        } catch (Exception e) { return false; }
    }

    /** The key for private messages between me and the owner of theirPub (the same on both phones). */
    synchronized byte[] dmKey(byte[] theirPub, byte[] netKey) {
        String k = U.b64(theirPub);
        byte[] cached = dmCache.get(k);
        if (cached != null) return cached;
        try {
            PublicKey them = pubFrom(theirPub);
            if (them == null) return null;
            KeyAgreement a = KeyAgreement.getInstance("ECDH");
            a.init(priv);
            a.doPhase(them, true);
            byte[] key = U.sha(U.utf("tirs-dm"), a.generateSecret(), netKey);
            dmCache.put(k, key);
            return key;
        } catch (Exception e) { return null; }
    }
}

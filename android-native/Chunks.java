package com.luachsport.tirs;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Bluetooth carries only small pieces (20 to ~500 bytes, depending on the phone). A whole message is cut into
 * pieces: the first byte of each says whether more follow (0) or it is the last (1).
 */
final class Chunks {
    static final int MAX_MESSAGE = 600_000;

    static List<byte[]> split(byte[] msg, int pieceSize) {
        int room = Math.max(1, pieceSize - 1);
        List<byte[]> out = new ArrayList<>();
        int pos = 0;
        do {
            int n = Math.min(room, msg.length - pos);
            byte[] p = new byte[n + 1];
            p[0] = (byte) (pos + n >= msg.length ? 1 : 0);
            System.arraycopy(msg, pos, p, 1, n);
            out.add(p);
            pos += n;
        } while (pos < msg.length);
        return out;
    }

    /** Puts the pieces of one connection back together. */
    static final class Joiner {
        private final ByteArrayOutputStream buf = new ByteArrayOutputStream();
        private boolean broken = false;

        /** The whole message once its last piece arrived, else null. Throws when a message is too big. */
        byte[] feed(byte[] piece) {
            if (piece == null || piece.length == 0) return null;
            if (broken) throw new IllegalStateException("too big");
            buf.write(piece, 1, piece.length - 1);
            if (buf.size() > MAX_MESSAGE) { broken = true; throw new IllegalStateException("too big"); }
            if (piece[0] != 1) return null;
            byte[] whole = buf.toByteArray();
            buf.reset();
            return whole;
        }
    }
}

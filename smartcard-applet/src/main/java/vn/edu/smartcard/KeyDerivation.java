package vn.edu.smartcard;

import javacard.framework.JCSystem;
import javacard.framework.Util;
import javacard.security.*;

/** RFC 8018 PBKDF2-HMAC-SHA256; one 32-byte block. No PIN hashing shortcut. */
public final class KeyDerivation {
    private final HMACKey key;
    private final Signature hmac;
    private final byte[] u;
    private final byte[] t;
    private final byte[] counter;

    public KeyDerivation() {
        key = (HMACKey)KeyBuilder.buildKey(KeyBuilder.TYPE_HMAC_TRANSIENT_DESELECT,
                KeyBuilder.LENGTH_HMAC_SHA_256_BLOCK_64, false);
        hmac = Signature.getInstance(Signature.ALG_HMAC_SHA_256, false);
        u = JCSystem.makeTransientByteArray((short)32, JCSystem.CLEAR_ON_DESELECT);
        t = JCSystem.makeTransientByteArray((short)32, JCSystem.CLEAR_ON_DESELECT);
        counter = JCSystem.makeTransientByteArray((short)4, JCSystem.CLEAR_ON_DESELECT);
        counter[3] = 1;
    }

    public void mac(byte[] k, short ko, short kl, byte[] data, short off, short len,
                    byte[] out, short oo) {
        key.setKey(k, ko, kl);
        hmac.init(key, Signature.MODE_SIGN);
        hmac.sign(data, off, len, out, oo);
        key.clearKey();
    }

    public void pbkdf2(byte[] password, short po, short pl, byte[] salt, short so,
                       short sl, short iterations, byte[] out, short oo) {
        if (iterations < 1) javacard.framework.ISOException.throwIt((short)0x6A80);
        key.setKey(password, po, pl);
        try {
            hmac.init(key, Signature.MODE_SIGN);
            hmac.update(salt, so, sl);
            Util.arrayFillNonAtomic(counter, (short)0, (short)4, (byte)0);
            counter[3] = 1;
            hmac.sign(counter, (short)0, (short)4, u, (short)0);
            Util.arrayCopyNonAtomic(u, (short)0, t, (short)0, (short)32);
            for (short i = 1; i < iterations; i++) {
                hmac.init(key, Signature.MODE_SIGN);
                hmac.sign(u, (short)0, (short)32, u, (short)0);
                for (short j = 0; j < 32; j++) t[j] ^= u[j];
            }
            Util.arrayCopyNonAtomic(t, (short)0, out, oo, (short)32);
        } finally {
            clear();
        }
    }

    public void clear() {
        key.clearKey();
        Util.arrayFillNonAtomic(u, (short)0, (short)32, (byte)0);
        Util.arrayFillNonAtomic(t, (short)0, (short)32, (byte)0);
    }
}

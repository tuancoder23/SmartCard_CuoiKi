package vn.edu.smartcard;

import javacard.framework.*;
import javacard.security.*;
import javacardx.crypto.Cipher;

/** RFC 3394 AES Key Wrap for a 256-bit MK; 256-bit KEK; integrity register checked. */
public final class KeyWrapping {
    private final AESKey kek;
    private final Cipher aes;
    private final byte[] work;
    private final byte[] block;

    public KeyWrapping() {
        kek = (AESKey)KeyBuilder.buildKey(KeyBuilder.TYPE_AES_TRANSIENT_DESELECT,
                KeyBuilder.LENGTH_AES_256, false);
        aes = Cipher.getInstance(Cipher.ALG_AES_BLOCK_128_ECB_NOPAD, false);
        work = JCSystem.makeTransientByteArray((short)40, JCSystem.CLEAR_ON_DESELECT);
        block = JCSystem.makeTransientByteArray((short)16, JCSystem.CLEAR_ON_DESELECT);
    }

    public void wrap(byte[] k, short ko, byte[] mk, short mo, byte[] out, short oo) {
        kek.setKey(k, ko);
        try {
            Util.arrayFillNonAtomic(work, (short)0, (short)8, (byte)0xA6);
            Util.arrayCopyNonAtomic(mk, mo, work, (short)8, (short)32);
            aes.init(kek, Cipher.MODE_ENCRYPT);
            for (short j = 0; j < 6; j++) {
                for (short i = 1; i <= 4; i++) {
                    Util.arrayCopyNonAtomic(work, (short)0, block, (short)0, (short)8);
                    Util.arrayCopyNonAtomic(work, (short)(i*8), block, (short)8, (short)8);
                    aes.doFinal(block, (short)0, (short)16, block, (short)0);
                    block[7] ^= (byte)(4*j+i);
                    Util.arrayCopyNonAtomic(block, (short)0, work, (short)0, (short)8);
                    Util.arrayCopyNonAtomic(block, (short)8, work, (short)(i*8), (short)8);
                }
            }
            Util.arrayCopyNonAtomic(work, (short)0, out, oo, (short)40);
        } finally { clear(); }
    }

    public void unwrap(byte[] k, short ko, byte[] wrapped, short wo, byte[] out, short oo) {
        kek.setKey(k, ko);
        try {
            Util.arrayCopyNonAtomic(wrapped, wo, work, (short)0, (short)40);
            aes.init(kek, Cipher.MODE_DECRYPT);
            for (short j = 5; j >= 0; j--) {
                for (short i = 4; i >= 1; i--) {
                    Util.arrayCopyNonAtomic(work, (short)0, block, (short)0, (short)8);
                    block[7] ^= (byte)(4*j+i);
                    Util.arrayCopyNonAtomic(work, (short)(i*8), block, (short)8, (short)8);
                    aes.doFinal(block, (short)0, (short)16, block, (short)0);
                    Util.arrayCopyNonAtomic(block, (short)0, work, (short)0, (short)8);
                    Util.arrayCopyNonAtomic(block, (short)8, work, (short)(i*8), (short)8);
                }
            }
            byte difference = 0;
            for (short i = 0; i < 8; i++) difference |= (byte)(work[i] ^ (byte)0xA6);
            if (difference != 0) ISOException.throwIt((short)0x6982);
            Util.arrayCopyNonAtomic(work, (short)8, out, oo, (short)32);
        } finally { clear(); }
    }

    public void clear() {
        kek.clearKey();
        Util.arrayFillNonAtomic(work, (short)0, (short)40, (byte)0);
        Util.arrayFillNonAtomic(block, (short)0, (short)16, (byte)0);
    }
}

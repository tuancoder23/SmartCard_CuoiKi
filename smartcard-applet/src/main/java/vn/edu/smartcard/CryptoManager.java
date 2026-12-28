package vn.edu.smartcard;

import javacard.framework.*;
import javacard.security.*;
import javacardx.crypto.Cipher;

/** All cleartext key bytes live in deselect-cleared RAM. */
final class CryptoManager {
    static final short ITERATIONS = 1024;
    private static final byte[] PIN_DOMAIN = {0x45,0x51,0x50,0x49,0x4E,1};
    private static final byte[] DEK_INFO = {0x45,0x51,0x2F,1,0x44,0x45,0x4B,1};
    private static final byte[] MAC_INFO = {0x45,0x51,0x2F,1,0x4D,0x41,0x43,1};
    private final RandomData random = RandomData.getInstance(RandomData.ALG_SECURE_RANDOM);
    private final HMACKey secret = (HMACKey)KeyBuilder.buildKey(KeyBuilder.TYPE_HMAC, (short)256, false);
    private final HMACKey macKey = (HMACKey)KeyBuilder.buildKey(KeyBuilder.TYPE_HMAC_TRANSIENT_DESELECT, (short)256, false);
    private final AESKey dek = (AESKey)KeyBuilder.buildKey(KeyBuilder.TYPE_AES_TRANSIENT_DESELECT, (short)128, false);
    private final Signature hmac = Signature.getInstance(Signature.ALG_HMAC_SHA_256, false);
    private final Cipher cbc = Cipher.getInstance(Cipher.ALG_AES_BLOCK_128_CBC_NOPAD, false);
    private final KeyDerivation kdf = new KeyDerivation();
    private final KeyWrapping wrapping = new KeyWrapping();
    private final byte[] mk = ram((short)32), seed = ram((short)32), kek = ram((short)32), prk = ram((short)32);
    private final byte[] plain = ram((short)208), encrypted = ram((short)208), tag = ram((short)32), header = ram((short)27), iv = ram((short)16);
    private final byte[] salt0 = new byte[16], salt1 = new byte[16];
    private final byte[] wrapped0 = new byte[40], wrapped1 = new byte[40];

    static byte[] ram(short n) { return JCSystem.makeTransientByteArray(n, JCSystem.CLEAR_ON_DESELECT); }
    void random(byte[] b, short o, short n) { random.generateData(b,o,n); }

    void initialize(byte[] pin, short off) {
        random(seed,(short)0,(short)32); secret.setKey(seed,(short)0,(short)32);
        random(mk,(short)0,(short)32); random(salt0,(short)0,(short)16);
        deriveKek(pin,off,salt0);
        wrapping.wrap(kek,(short)0,mk,(short)0,wrapped0,(short)0);
        expand();
        wipe(seed); wipe(kek);
    }
    private void deriveKek(byte[] pin, short off, byte[] salt) {
        hmac.init(secret,Signature.MODE_SIGN);
        hmac.update(PIN_DOMAIN,(short)0,(short)PIN_DOMAIN.length);
        hmac.sign(pin,off,(short)6,seed,(short)0);
        kdf.pbkdf2(seed,(short)0,(short)32,salt,(short)0,(short)16,ITERATIONS,kek,(short)0);
        wipe(seed);
    }
    void unlock(byte slot, byte[] pin, short off) {
        deriveKek(pin,off,slot == 0 ? salt0 : salt1);
        wrapping.unwrap(kek,(short)0,slot == 0 ? wrapped0 : wrapped1,(short)0,mk,(short)0);
        wipe(kek); expand();
    }
    byte preparePinChange(byte currentSlot, byte[] pin, short off) {
        byte next = (byte)(1-currentSlot);
        byte[] salt = next == 0 ? salt0 : salt1;
        byte[] wrapped = next == 0 ? wrapped0 : wrapped1;
        random(salt,(short)0,(short)16); deriveKek(pin,off,salt);
        wrapping.wrap(kek,(short)0,mk,(short)0,wrapped,(short)0);
        // Check the staged wrap without overwriting the only cleartext MK.
        wrapping.unwrap(kek,(short)0,wrapped,(short)0,seed,(short)0);
        if (!equal(seed,(short)0,mk,(short)0,(short)32)) ISOException.throwIt((short)0x6982);
        wipe(seed); wipe(kek); return next;
    }
    private void expand() {
        // RFC 5869 extract: absent salt means 32 zero octets.
        wipe(seed);
        kdf.mac(seed,(short)0,(short)32,mk,(short)0,(short)32,prk,(short)0);
        kdf.mac(prk,(short)0,(short)32,DEK_INFO,(short)0,(short)DEK_INFO.length,seed,(short)0);
        dek.setKey(seed,(short)0);
        kdf.mac(prk,(short)0,(short)32,MAC_INFO,(short)0,(short)MAC_INFO.length,seed,(short)0);
        macKey.setKey(seed,(short)0,(short)32); wipe(seed); wipe(prk);
    }
    private void metadata(byte type, short version, short total, short index, short len, byte[] cardId) {
        Util.arrayCopyNonAtomic(cardId,(short)0,header,(short)0,(short)18);
        header[18]=type; Util.setShort(header,(short)19,version); Util.setShort(header,(short)21,total);
        Util.setShort(header,(short)23,index); Util.setShort(header,(short)25,len);
    }
    void seal(byte type, short version, short total, short index, short len, byte[] cardId,
              byte[] data, short off, byte[] store, short so) {
        try {
            wipe(plain); Util.arrayCopyNonAtomic(data,off,plain,(short)0,len);
            Util.arrayFillNonAtomic(plain,(short)192,(short)16,(byte)16);
            random(iv,(short)0,(short)16);
            cbc.init(dek,Cipher.MODE_ENCRYPT,iv,(short)0,(short)16);
            cbc.doFinal(plain,(short)0,(short)208,encrypted,(short)0);
            Util.arrayCopyNonAtomic(iv,(short)0,store,so,(short)16);
            Util.arrayCopyNonAtomic(encrypted,(short)0,store,(short)(so+16),(short)208);
            metadata(type,version,total,index,len,cardId);
            hmac.init(macKey,Signature.MODE_SIGN); hmac.update(header,(short)0,(short)27);
            hmac.sign(store,so,(short)224,tag,(short)0);
            Util.arrayCopyNonAtomic(tag,(short)0,store,(short)(so+224),(short)32);
        } finally { wipe(plain); wipe(encrypted); wipe(iv); wipe(tag); wipe(header); }
    }
    void open(byte type, short version, short total, short index, short len, byte[] cardId,
              byte[] store, short so, byte[] out, short off) {
        try {
            metadata(type,version,total,index,len,cardId);
            hmac.init(macKey,Signature.MODE_SIGN); hmac.update(header,(short)0,(short)27);
            hmac.sign(store,so,(short)224,tag,(short)0);
            if (!equal(tag,(short)0,store,(short)(so+224),(short)32)) ISOException.throwIt((short)0x6982);
            cbc.init(dek,Cipher.MODE_DECRYPT,store,so,(short)16);
            cbc.doFinal(store,(short)(so+16),(short)208,plain,(short)0);
            byte bad=0;
            for(short i=192;i<208;i++) bad |= (byte)(plain[i]^16);
            for(short i=len;i<192;i++) bad |= plain[i];
            if(bad!=0) ISOException.throwIt((short)0x6982);
            Util.arrayCopyNonAtomic(plain,(short)0,out,off,len);
        } finally { wipe(plain); wipe(tag); wipe(header); }
    }
    void clear() {
        wipe(mk); wipe(seed); wipe(kek); wipe(prk); wipe(plain); wipe(encrypted); wipe(tag); wipe(header); wipe(iv);
        dek.clearKey(); macKey.clearKey(); kdf.clear(); wrapping.clear();
    }
    static boolean equal(byte[] a, short ao, byte[] b, short bo, short n) {
        byte d=0; for(short i=0;i<n;i++) d |= (byte)(a[(short)(ao+i)]^b[(short)(bo+i)]); return d==0;
    }
    static void wipe(byte[] b) { Util.arrayFillNonAtomic(b,(short)0,(short)b.length,(byte)0); }
}

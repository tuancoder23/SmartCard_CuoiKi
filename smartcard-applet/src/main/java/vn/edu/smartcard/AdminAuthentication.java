package vn.edu.smartcard;

import javacard.framework.*;
import javacard.security.*;

/** Installation provisions only the issuer's P-256 public point; no shared default key. */
final class AdminAuthentication {
    static final byte[] DOMAIN={0x45,0x51,0x41,0x44,0x4D,0x49,0x4E,1};
    private static final byte[] P={(byte)255,(byte)255,(byte)255,(byte)255,0,0,0,1,0,0,0,0,0,0,0,0,0,0,0,0,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255};
    private static final byte[] A={(byte)255,(byte)255,(byte)255,(byte)255,0,0,0,1,0,0,0,0,0,0,0,0,0,0,0,0,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)252};
    private static final byte[] B={0x5a,(byte)0xc6,0x35,(byte)0xd8,(byte)0xaa,0x3a,(byte)0x93,(byte)0xe7,(byte)0xb3,(byte)0xeb,(byte)0xbd,0x55,0x76,(byte)0x98,(byte)0x86,(byte)0xbc,0x65,0x1d,0x06,(byte)0xb0,(byte)0xcc,0x53,(byte)0xb0,(byte)0xf6,0x3b,(byte)0xce,0x3c,0x3e,0x27,(byte)0xd2,0x60,0x4b};
    private static final byte[] G={4,0x6b,0x17,(byte)0xd1,(byte)0xf2,(byte)0xe1,0x2c,0x42,0x47,(byte)0xf8,(byte)0xbc,(byte)0xe6,(byte)0xe5,0x63,(byte)0xa4,0x40,(byte)0xf2,0x77,3,0x7d,(byte)0x81,0x2d,(byte)0xeb,0x33,(byte)0xa0,(byte)0xf4,(byte)0xa1,0x39,0x45,(byte)0xd8,(byte)0x98,(byte)0xc2,(byte)0x96,0x4f,(byte)0xe3,0x42,(byte)0xe2,(byte)0xfe,0x1a,0x7f,(byte)0x9b,(byte)0x8e,(byte)0xe7,(byte)0xeb,0x4a,0x7c,0x0f,(byte)0x9e,0x16,0x2b,(byte)0xce,0x33,0x57,0x6b,0x31,0x5e,(byte)0xce,(byte)0xcb,(byte)0xb6,0x40,0x68,0x37,(byte)0xbf,0x51,(byte)0xf5};
    private static final byte[] R={(byte)0xff,(byte)0xff,(byte)0xff,(byte)0xff,0,0,0,0,(byte)0xff,(byte)0xff,(byte)0xff,(byte)0xff,(byte)0xff,(byte)0xff,(byte)0xff,(byte)0xff,(byte)0xbc,(byte)0xe6,(byte)0xfa,(byte)0xad,(byte)0xa7,0x17,(byte)0x9e,(byte)0x84,(byte)0xf3,(byte)0xb9,(byte)0xca,(byte)0xc2,(byte)0xfc,0x63,0x25,0x51};
    private final ECPublicKey key=(ECPublicKey)KeyBuilder.buildKey(KeyBuilder.TYPE_EC_FP_PUBLIC,(short)256,false);
    private final Signature verifier=Signature.getInstance(Signature.ALG_ECDSA_SHA_256,false);
    private final MessageDigest digest=MessageDigest.getInstance(MessageDigest.ALG_SHA_256,false);
    private final byte[] request=CryptoManager.ram((short)35), nonce=CryptoManager.ram((short)32), hash=CryptoManager.ram((short)32), flags=CryptoManager.ram((short)2);
    AdminAuthentication(byte[] point,short off) {
        key.setFieldFP(P,(short)0,(short)32); key.setA(A,(short)0,(short)32); key.setB(B,(short)0,(short)32);
        key.setG(G,(short)0,(short)65); key.setR(R,(short)0,(short)32); key.setK((short)1); key.setW(point,off,(short)65);
    }
    void challenge(byte[] b,short o,short n,byte[] out,CryptoManager crypto) {
        clear(); if(n!=35)ISOException.throwIt((short)0x6700);
        Util.arrayCopyNonAtomic(b,o,request,(short)0,(short)35);
        crypto.random(nonce,(short)0,(short)32); flags[0]=1;
        Util.arrayCopyNonAtomic(nonce,(short)0,out,(short)0,(short)32);
    }
    void authenticate(byte[] b,short o,short n) {
        if(flags[0]!=1)ISOException.throwIt((short)0x6982);
        flags[0]=0; flags[1]=0;
        try {
            verifier.init(key,Signature.MODE_VERIFY); verifier.update(DOMAIN,(short)0,(short)DOMAIN.length);
            verifier.update(nonce,(short)0,(short)32);
            if(!verifier.verify(request,(short)0,(short)35,b,o,n))ISOException.throwIt((short)0x6982);
            flags[1]=1;
        } finally { CryptoManager.wipe(nonce); }
    }
    boolean consume(byte ins,byte p1,byte p2,byte[] b,short o,short n) {
        boolean available=flags[1]==1; flags[1]=0;
        if(!available)return false;
        digest.reset(); digest.doFinal(b,o,n,hash,(short)0);
        boolean ok=request[0]==ins && request[1]==p1 && request[2]==p2 && CryptoManager.equal(request,(short)3,hash,(short)0,(short)32);
        CryptoManager.wipe(hash); CryptoManager.wipe(request); return ok;
    }
    void invalidateGrant() { flags[1]=0; }
    void clear() { CryptoManager.wipe(request); CryptoManager.wipe(nonce); CryptoManager.wipe(hash); CryptoManager.wipe(flags); }
}

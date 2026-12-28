package vn.edu.smartcard;

import javacard.framework.*;

/** Two persistent slots; sequential 192-byte plaintext chunks; 256-byte sealed records. */
final class EncryptedStore {
    static final short CHUNK = 192;
    private final byte[] slot0, slot1;
    private final short max;
    private final byte type;
    private final short[] pending = JCSystem.makeTransientShortArray((short)2,JCSystem.CLEAR_ON_DESELECT);
    private byte active;
    private short total, version;

    EncryptedStore(byte type, short max) {
        this.type=type; this.max=max;
        short records=(short)((short)(max+191)/192);
        short bytes=(short)(records*256);
        slot0=new byte[bytes]; slot1=new byte[bytes];
    }
    short size() { return total; }
    short generation() { return version; }
    void cancel() { pending[0]=0; pending[1]=0; }
    void begin(short length) {
        if(length<=0 || length>max) ISOException.throwIt((short)0x6A80);
        if(version==32767) ISOException.throwIt((short)0x6985);
        pending[0]=length; pending[1]=0;
    }
    void write(short offset, byte[] b, short o, short n, CryptoManager crypto, byte[] id) {
        short expected=(short)(pending[0]-pending[1]); if(expected>CHUNK) expected=CHUNK;
        if(pending[0]==0 || pending[1]==pending[0]) ISOException.throwIt((short)0x6985);
        if(offset<0 || offset!=pending[1] || n!=expected) ISOException.throwIt((short)0x6A80);
        crypto.seal(type,(short)(version+1),pending[0],(short)(offset/CHUNK),n,id,b,o,
                active==0?slot1:slot0,(short)((short)(offset/CHUNK)*256));
        pending[1]=(short)(pending[1]+n);
    }
    void commit(CryptoManager crypto, byte[] id, byte[] checkBuffer) {
        if(pending[0]==0 || pending[0]!=pending[1]) ISOException.throwIt((short)0x6985);
        byte[] slot=active==0?slot1:slot0;
        for(short offset=0;offset<pending[0];offset=(short)(offset+CHUNK)) {
            short n=(short)(pending[0]-offset); if(n>CHUNK)n=CHUNK;
            crypto.open(type,(short)(version+1),pending[0],(short)(offset/CHUNK),n,id,slot,
                    (short)((short)(offset/CHUNK)*256),checkBuffer,type==1?offset:(short)0);
        }
        if(type==1) ProfileCodec.validate(checkBuffer,pending[0]);
        JCSystem.beginTransaction();
        active=(byte)(1-active); total=pending[0]; version++;
        JCSystem.commitTransaction(); cancel();
    }
    short read(short offset, byte[] out, CryptoManager crypto, byte[] id) {
        if(total==0) ISOException.throwIt((short)0x6985);
        if(offset<0 || offset>=total || offset%CHUNK!=0) ISOException.throwIt((short)0x6A80);
        short n=(short)(total-offset); if(n>CHUNK)n=CHUNK;
        crypto.open(type,version,total,(short)(offset/CHUNK),n,id,active==0?slot0:slot1,
                (short)((short)(offset/CHUNK)*256),out,(short)0); return n;
    }
    void verifyCommitted(CryptoManager crypto,byte[] id,byte[] scratch) {
        if(total==0)ISOException.throwIt((short)0x6985);
        for(short offset=0;offset<total;offset=(short)(offset+CHUNK)) {
            short n=(short)(total-offset);if(n>CHUNK)n=CHUNK;
            crypto.open(type,version,total,(short)(offset/CHUNK),n,id,active==0?slot0:slot1,
                    (short)((short)(offset/CHUNK)*256),scratch,(short)0);
        }
        CryptoManager.wipe(scratch);
    }
}

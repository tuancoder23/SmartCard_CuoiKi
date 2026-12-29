package vn.edu.smartcard;

import javacard.framework.*;
import javacard.security.*;

public final class EquipmentCard extends Applet {
    private static final byte UNISSUED=0, ISSUING=1, ACTIVE=2, LOCKED=3;
    private static final byte[] SIGN_DOMAIN={0x45,0x51,1};
    private static final byte[] DEFAULT_PIN={'1','2','3','4','5','6'};
    private final OwnerPIN pin0=new OwnerPIN((byte)3,(byte)6), pin1=new OwnerPIN((byte)3,(byte)6);
    private final CryptoManager crypto=new CryptoManager();
    private final AdminAuthentication admin;
    private final EncryptedStore profile=new EncryptedStore((byte)1,(short)768);
    private final EncryptedStore photo=new EncryptedStore((byte)2,(short)4096);
    private final KeyPair identity=new KeyPair(KeyPair.ALG_RSA_CRT,KeyBuilder.LENGTH_RSA_2048);
    private final Signature signer=Signature.getInstance(Signature.ALG_RSA_SHA_256_PKCS1,false);
    private final byte[] cardId=new byte[18];
    private final byte[] input=CryptoManager.ram((short)240), output=CryptoManager.ram((short)256);
    private final byte[] check=CryptoManager.ram((short)768), verifiedPin=CryptoManager.ram((short)6), flags=CryptoManager.ram((short)3);
    private byte state, pinSlot;
    private boolean mustChangePin;

    private EquipmentCard(byte[] parameters, short pointOffset) { admin=new AdminAuthentication(parameters,pointOffset); }
    public static void install(byte[] data, short offset, byte length) {
        short end=(short)(offset+(short)(length&255));
        if(end>data.length || (short)(end-offset)<3)ISOException.throwIt((short)0x6A80);
        short p=(short)((short)(offset+1)+(short)(data[offset]&255));
        if(p>=end)ISOException.throwIt((short)0x6A80);
        p=(short)((short)(p+1)+(short)(data[p]&255));
        if(p>=end || data[p]!=65 || (short)(p+66)!=end)ISOException.throwIt((short)0x6A80);
        new EquipmentCard(data,(short)(p+1)).register();
    }
    private OwnerPIN pin() { return pinSlot==0?pin0:pin1; }
    public boolean select() { clearSession();return true; }
    public void deselect() { clearSession(); }
    private void clearSession() {
        pin0.reset();pin1.reset();crypto.clear();admin.clear();profile.cancel();photo.cancel();
        CryptoManager.wipe(flags);CryptoManager.wipe(verifiedPin);CryptoManager.wipe(check);
    }
    private void noData(short n) { if(n!=0)ISOException.throwIt((short)0x6700); }
    private void needAdmin(boolean authorized) { if(!authorized)ISOException.throwIt((short)0x6982); }
    private void needState(byte expected) { if(state!=expected)ISOException.throwIt((short)0x6985); }
    private void needKeys() {
        if(state!=ACTIVE && state!=ISSUING)ISOException.throwIt((short)0x6985);
        if(flags[0]!=1)ISOException.throwIt((short)0x6982);
    }
    private void needUser() {
        needState(ACTIVE);
        if(mustChangePin || flags[1]!=1 || !pin().isValidated())ISOException.throwIt((short)0x6982);
    }
    private short receive(APDU a) {
        short read=a.setIncomingAndReceive(), n=a.getIncomingLength(), total=0;
        if(n<0 || n>240)ISOException.throwIt((short)0x6700);
        short dataOffset=a.getOffsetCdata();
        while(total<n) {
            if(read<=0 || read>(short)(n-total))ISOException.throwIt((short)0x6700);
            Util.arrayCopyNonAtomic(a.getBuffer(),dataOffset,input,total,read);total+=read;
            if(total<n)read=a.receiveBytes(dataOffset);
        }
        return n;
    }
    public void process(APDU apdu) {
        if (selectingApplet()) return;
        byte[] b = apdu.getBuffer();
        try {
            if(b[0]!=(byte)0x80)ISOException.throwIt(ISO7816.SW_CLA_NOT_SUPPORTED);
            byte ins=b[1], p1=b[2], p2=b[3];
            short n=receive(apdu);
            boolean authorized=admin.consume(ins,p1,p2,input,(short)0,n);
            boolean offsetCommand=ins==0x31 || ins==0x33 || ins==0x41 || ins==0x43;
            if(!offsetCommand && !(ins==0x50 && (p1==0 || p1==1) && p2==0) && (p1!=0 || p2!=0))ISOException.throwIt((short)0x6A86);
            short offset=(short)((short)((short)(p1&255)<<8)|(short)(p2&255)), responseLength=0;
            switch(ins) {
                case 0x10:
                    noData(n); output[0]=state;output[1]=(byte)(mustChangePin?1:0);
                    output[2]=state==UNISSUED?0:pin().getTriesRemaining();output[3]=flags[1];responseLength=4;break;
                case 0x11:
                    noData(n);if(state==UNISSUED)ISOException.throwIt((short)0x6985);
                    Util.arrayCopyNonAtomic(cardId,(short)0,output,(short)0,(short)18);responseLength=18;break;
                case 0x22:
                    noData(n);output[0]=state==UNISSUED?0:pin().getTriesRemaining();responseLength=1;break;
                case 0x23: noData(n);clearSession();break;
                case 0x70: admin.challenge(input,(short)0,n,output,crypto);responseLength=32;break;
                case 0x71: admin.authenticate(input,(short)0,n);break;
                case 0x01:
                    needAdmin(authorized);needState(UNISSUED);if(n!=24)ISOException.throwIt((short)0x6700);
                    ProfileCodec.cardId(input,(short)0,(short)18);ProfileCodec.pin(input,(short)18,(short)6);
                    if(!CryptoManager.equal(input,(short)18,DEFAULT_PIN,(short)0,(short)6))ISOException.throwIt((short)0x6A80);
                    crypto.initialize(input,(short)18);pin0.update(input,(short)18,(byte)6);identity.genKeyPair();
                    Util.arrayCopyNonAtomic(input,(short)0,cardId,(short)0,(short)18);
                    JCSystem.beginTransaction();pinSlot=0;mustChangePin=true;state=ISSUING;JCSystem.commitTransaction();flags[0]=1;break;
                case 0x02:
                    needAdmin(authorized);noData(n);needState(ISSUING);needKeys();
                    if(profile.size()==0 || photo.size()==0)ISOException.throwIt((short)0x6985);
                    state=ACTIVE;clearSession();break;
                case 0x03:
                    needAdmin(authorized);noData(n);needState(ACTIVE);state=LOCKED;clearSession();break;
                case 0x04:
                    needAdmin(authorized);noData(n);needState(LOCKED);
                    if(pin().getTriesRemaining()==0)ISOException.throwIt((short)0x6983);
                    state=ACTIVE;clearSession();break;
                case 0x20: responseLength=verifyPin(n);break;
                case 0x21: changePin(n);break;
                case 0x30: case 0x34:
                    needAdmin(authorized);needState(ins==0x30?ISSUING:ACTIVE);needKeys();
                    if(n!=2)ISOException.throwIt((short)0x6700);profile.begin(Util.getShort(input,(short)0));break;
                case 0x31:
                    needAdmin(authorized);needKeys();profile.write(offset,input,(short)0,n,crypto,cardId);break;
                case 0x32:
                    needAdmin(authorized);needKeys();noData(n);profile.commit(crypto,cardId,check);CryptoManager.wipe(check);break;
                case 0x33:
                    needUser();noData(n);profile.verifyCommitted(crypto,cardId,check);responseLength=profile.read(offset,output,crypto,cardId);break;
                case 0x40:
                    needAdmin(authorized);needKeys();if(n!=2)ISOException.throwIt((short)0x6700);photo.begin(Util.getShort(input,(short)0));break;
                case 0x41:
                    needAdmin(authorized);needKeys();photo.write(offset,input,(short)0,n,crypto,cardId);break;
                case 0x42:
                    needAdmin(authorized);needKeys();noData(n);photo.commit(crypto,cardId,check);CryptoManager.wipe(check);break;
                case 0x43:
                    needUser();noData(n);photo.verifyCommitted(crypto,cardId,check);responseLength=photo.read(offset,output,crypto,cardId);break;
                case 0x44:
                    needUser();noData(n);Util.setShort(output,(short)0,photo.size());Util.setShort(output,(short)2,EncryptedStore.CHUNK);
                    Util.setShort(output,(short)4,photo.generation());Util.setShort(output,(short)6,profile.size());responseLength=8;break;
                case 0x50:
                    noData(n);if(state==UNISSUED)ISOException.throwIt((short)0x6985);
                    RSAPublicKey pub=(RSAPublicKey)identity.getPublic();
                    responseLength=p1==0?pub.getExponent(output,(short)0):pub.getModulus(output,(short)0);break;
                case 0x51: case 0x52:
                    needUser();if(ins==0x52) {if(flags[2]!=1)ISOException.throwIt((short)0x6982);flags[2]=0;}
                    if(ins==0x51)flags[2]=0;
                    if(n!=(ins==0x51?32:65))ISOException.throwIt((short)0x6700);
                    if(ins==0x52 && input[16]!=1 && input[16]!=2)ISOException.throwIt((short)0x6A80);
                    signer.init(identity.getPrivate(),Signature.MODE_SIGN);signer.update(SIGN_DOMAIN,(short)0,(short)3);
                    output[0]=(byte)(ins==0x51?1:2);signer.update(output,(short)0,(short)1);signer.update(cardId,(short)0,(short)18);
                    responseLength=signer.sign(input,(short)0,n,output,(short)0);break;
                default: ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
            }
            if(responseLength>0) {
                short le=apdu.setOutgoing();if(le<responseLength)ISOException.throwIt((short)0x6700);
                apdu.setOutgoingLength(responseLength);apdu.sendBytesLong(output,(short)0,responseLength);
            }
        } catch(RuntimeException error) {
            if(JCSystem.getTransactionDepth()!=0)JCSystem.abortTransaction();
            clearSession();throw error;
        } finally {
            CryptoManager.wipe(input);CryptoManager.wipe(output);CryptoManager.wipe(check);
            Util.arrayFillNonAtomic(b,(short)0,(short)b.length,(byte)0);
        }
    }
    private short verifyPin(short n) {
        clearSession();needKeysState();
        if(pin().getTriesRemaining()==0)ISOException.throwIt((short)0x6983);
        ProfileCodec.pin(input,(short)0,n);
        if(!pin().check(input,(short)0,(byte)n))ISOException.throwIt((short)(0x63C0|pin().getTriesRemaining()));
        crypto.unlock(pinSlot,input,(short)0);flags[0]=1;
        Util.arrayCopyNonAtomic(input,(short)0,verifiedPin,(short)0,(short)6);
        if(!mustChangePin && state==ACTIVE) {flags[1]=1;flags[2]=1;}
        output[0]=(byte)(mustChangePin?1:0);return 1;
    }
    private void needKeysState() { if(state!=ACTIVE && state!=ISSUING)ISOException.throwIt((short)0x6985); }
    private void changePin(short n) {
        needState(ACTIVE);needKeys();if(!pin().isValidated())ISOException.throwIt((short)0x6982);
        ProfileCodec.pin(input,(short)0,n);
        if(CryptoManager.equal(input,(short)0,verifiedPin,(short)0,(short)6)
                || CryptoManager.equal(input,(short)0,DEFAULT_PIN,(short)0,(short)6))ISOException.throwIt((short)0x6A80);
        byte next=crypto.preparePinChange(pinSlot,input,(short)0);
        // OwnerPIN.update participates in transactions, but staging into an inactive instance
        // keeps the final atomic operation tiny. Its retry counter is never used until commit.
        (next==0?pin0:pin1).update(input,(short)0,(byte)6);
        JCSystem.beginTransaction();pinSlot=next;mustChangePin=false;JCSystem.commitTransaction();
        clearSession();
    }
}

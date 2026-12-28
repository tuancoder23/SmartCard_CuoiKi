package vn.edu.smartcard;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Field;
import java.util.Arrays;
import javacard.security.Key;

/** Test-only memory fault injection. No helper or debug APDU is packaged into the CAP. */
class PersistenceTest {
    private CardFixture f;
    private Object app, crypto;
    @BeforeEach void setup() throws Exception {
        f=new CardFixture();f.activate();app=f.runtime.lookupApplet(f.aid).getApplet();crypto=field(app,"crypto");
    }
    @ParameterizedTest @ValueSource(ints={0,20,240}) void modifiedPhotoIvCiphertextOrMacIsRejectedBeforePlaintext(int index) throws Exception {
        active("photo")[index]^=1;
        javax.smartcardio.ResponseAPDU r=f.client.send(0x43,new byte[0]);assertEquals(0x6982,r.getSW());assertEquals(0,r.getData().length);
    }
    @Test void modifiedProfileIsRejectedBeforePlaintext() throws Exception {
        active("profile")[16]^=1;assertEquals(0x6982,f.client.send(0x33,new byte[0]).getSW());
    }
    @Test void swappingPhotoChunksIsDetected() throws Exception {
        byte[] data=active("photo"),first=Arrays.copyOfRange(data,0,256);System.arraycopy(data,256,data,0,256);System.arraycopy(first,0,data,256,256);
        assertEquals(0x6982,f.client.send(0x43,new byte[0]).getSW());
    }
    @Test void corruptionInLaterPhotoChunkPreventsReturningEvenFirstChunk() throws Exception {
        active("photo")[5*256+20]^=1;
        javax.smartcardio.ResponseAPDU r=f.client.send(0x43,new byte[0]);assertEquals(0x6982,r.getSW());assertEquals(0,r.getData().length);
    }
    @Test void badWrappedMasterKeyPreventsCompletePinAuthentication() throws Exception {
        String slot=((Byte)field(app,"pinSlot"))==0?"wrapped0":"wrapped1";
        ((byte[])field(crypto,slot))[0]^=1;
        assertEquals(0x6982,f.client.send(0x20,CardFixture.PIN).getSW());
        assertEquals(0,f.client.send(0x10,new byte[0]).getData()[3]);
    }
    @Test void pinChangeOnlyChangesWrappingAndKeepsMasterIdentityAndCiphertext() throws Exception {
        byte[] master=((byte[])field(crypto,"mk")).clone(),profile=active("profile").clone(),photo=active("photo").clone();
        byte oldSlot=(Byte)field(app,"pinSlot");
        byte[] oldWrap=((byte[])field(crypto,oldSlot==0?"wrapped0":"wrapped1")).clone();
        byte[] oldSalt=((byte[])field(crypto,oldSlot==0?"salt0":"salt1")).clone();
        byte[] publicKey=f.client.cardPublicKey().getEncoded();
        byte[] newPin="987654".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        assertEquals(0x9000,f.client.send(0x21,newPin).getSW());
        assertTrue(allZero((byte[])field(crypto,"mk")));
        assertEquals(0x9000,f.client.send(0x20,newPin).getSW());
        byte newSlot=(Byte)field(app,"pinSlot");assertNotEquals(oldSlot,newSlot);
        assertFalse(Arrays.equals(oldWrap,(byte[])field(crypto,newSlot==0?"wrapped0":"wrapped1")));
        assertFalse(Arrays.equals(oldSalt,(byte[])field(crypto,newSlot==0?"salt0":"salt1")));
        assertArrayEquals(master,(byte[])field(crypto,"mk"));assertArrayEquals(profile,active("profile"));assertArrayEquals(photo,active("photo"));
        assertArrayEquals(publicKey,f.client.cardPublicKey().getEncoded());
    }
    @Test void cardsHaveDifferentMasterSecrets() throws Exception {
        byte[] first=((byte[])field(crypto,"mk")).clone();CardFixture other=new CardFixture();other.activate();
        Object otherCrypto=field(other.runtime.lookupApplet(other.aid).getApplet(),"crypto");
        assertFalse(Arrays.equals(first,(byte[])field(otherCrypto,"mk")));
    }
    @ParameterizedTest @ValueSource(ints={0,1,2}) void logoutDeselectAndResetWipeKeysAndVerifiedPin(int event) throws Exception {
        if(event==0)f.client.send(0x23,new byte[0]);else if(event==1)f.client.select();else f.reset();
        for(String name:new String[]{"mk","seed","kek","prk","plain","encrypted","tag","header","iv"})assertTrue(allZero((byte[])field(crypto,name)),name);
        assertFalse(((Key)field(crypto,"dek")).isInitialized());assertFalse(((Key)field(crypto,"macKey")).isInitialized());
        assertTrue(allZero((byte[])field(app,"verifiedPin")));
    }
    @Test void persistentRecordBytesAreEncrypted() throws Exception {
        assertFalse(contains(active("profile"),"Nguyễn Văn An".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertFalse(contains(active("photo"),Arrays.copyOf(f.photo,32)));
    }
    @Test void resetBeforeSlotCommitKeepsOldPinAndWrappedKeyPair() throws Exception {
        // Stage exactly the same inactive slot used by CHANGE_PIN, then reset before the
        // active selector transaction. This does not emulate an interruption inside commit.
        byte slot=(Byte)field(app,"pinSlot");byte[] fresh="987654".getBytes();
        ((CryptoManager)crypto).preparePinChange(slot,fresh,(short)0);
        ((javacard.framework.OwnerPIN)field(app,slot==0?"pin1":"pin0")).update(fresh,(short)0,(byte)6);
        f.reset();assertEquals(0x9000,f.client.send(0x20,CardFixture.PIN).getSW());
        assertArrayEquals(f.profile,f.client.readBlob(false,f.profile.length));
        assertEquals(0x63C2,f.client.send(0x20,fresh).getSW());
    }
    private byte[] active(String name) throws Exception {Object store=field(app,name);byte slot=(Byte)field(store,"active");return (byte[])field(store,slot==0?"slot0":"slot1");}
    static Object field(Object o,String name) throws Exception {Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    static boolean allZero(byte[] b) {for(byte v:b)if(v!=0)return false;return true;}
    static boolean contains(byte[] all,byte[] needle) {for(int p=0;p<=all.length-needle.length;p++){int j=0;while(j<needle.length && all[p+j]==needle[j])j++;if(j==needle.length)return true;}return false;}
}

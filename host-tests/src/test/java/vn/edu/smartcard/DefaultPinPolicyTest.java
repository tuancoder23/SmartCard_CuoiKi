package vn.edu.smartcard;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.Arrays;

class DefaultPinPolicyTest {
    @Test void firstChangeOnlyRewrapsTheSameKeysAndLeavesBothCiphertextsUntouched() throws Exception {
        CardFixture f=new CardFixture();f.issue();f.client.send(0x20,CardFixture.TEMP);
        Object app=PersistenceTest.field(f.runtime.lookupApplet(f.aid).getApplet(),"crypto");
        byte[] master=((byte[])PersistenceTest.field(app,"mk")).clone(),dek=new byte[16],mac=new byte[32];
        ((javacard.security.AESKey)PersistenceTest.field(app,"dek")).getKey(dek,(short)0);
        ((javacard.security.HMACKey)PersistenceTest.field(app,"macKey")).getKey(mac,(short)0);
        Object card=f.runtime.lookupApplet(f.aid).getApplet();byte[][] encrypted=new byte[2][];String[] names={"profile","photo"};
        for(int i=0;i<2;i++){Object store=PersistenceTest.field(card,names[i]);encrypted[i]=((byte[])PersistenceTest.field(store,(Byte)PersistenceTest.field(store,"active")==0?"slot0":"slot1")).clone();}
        byte[] rsa=f.client.cardPublicKey().getEncoded(),salt=((byte[])PersistenceTest.field(app,"salt0")).clone(),wrapped=((byte[])PersistenceTest.field(app,"wrapped0")).clone();
        assertEquals(0x9000,f.client.send(0x21,CardFixture.PIN).getSW());assertTrue(PersistenceTest.allZero((byte[])PersistenceTest.field(app,"mk")));
        assertEquals(0x9000,f.client.send(0x20,CardFixture.PIN).getSW());assertArrayEquals(master,(byte[])PersistenceTest.field(app,"mk"));
        byte[] nextDek=new byte[16],nextMac=new byte[32];((javacard.security.AESKey)PersistenceTest.field(app,"dek")).getKey(nextDek,(short)0);((javacard.security.HMACKey)PersistenceTest.field(app,"macKey")).getKey(nextMac,(short)0);assertArrayEquals(dek,nextDek);assertArrayEquals(mac,nextMac);
        assertFalse(Arrays.equals(salt,(byte[])PersistenceTest.field(app,"salt1")));assertFalse(Arrays.equals(wrapped,(byte[])PersistenceTest.field(app,"wrapped1")));assertArrayEquals(rsa,f.client.cardPublicKey().getEncoded());
        for(int i=0;i<2;i++){Object store=PersistenceTest.field(card,names[i]);assertArrayEquals(encrypted[i],(byte[])PersistenceTest.field(store,(Byte)PersistenceTest.field(store,"active")==0?"slot0":"slot1"));}
    }
    @Test void issuanceRejectsAnAdministratorChosenInitialPin() throws Exception {
        CardFixture f=new CardFixture();
        assertEquals(0x6A80,f.admin(1,"SC-20261228-000001654321".getBytes(StandardCharsets.US_ASCII)).getSW());
        assertEquals(0,f.client.send(0x10,new byte[0]).getData()[0]);
        f.issue();
        assertEquals(1,f.client.send(0x20,CardFixture.TEMP).getData()[0]);
    }
    @ParameterizedTest @ValueSource(strings={"12345","1234567","12x456","１２３４５６","123456"})
    void newPinMustBeSixAsciiDigitsAndNeverTheDefault(String value) throws Exception {
        CardFixture f=new CardFixture();f.issue();
        assertEquals(0x9000,f.client.send(0x20,CardFixture.TEMP).getSW());
        assertEquals(0x6A80,f.client.send(0x21,value.getBytes(StandardCharsets.UTF_8)).getSW());
        assertEquals(1,f.client.send(0x10,new byte[0]).getData()[1]);
    }
    @Test void defaultCannotBeRestoredAfterFirstChangeAndLeadingZeroIsPreserved() throws Exception {
        CardFixture f=new CardFixture();f.activate();
        assertEquals(0x6A80,f.client.send(0x21,CardFixture.TEMP).getSW());
        assertEquals(0x9000,f.client.send(0x20,CardFixture.PIN).getSW());
        byte[] pin="000012".getBytes(StandardCharsets.US_ASCII);
        assertEquals(0x9000,f.client.send(0x21,pin).getSW());
        assertEquals(0,f.client.send(0x10,new byte[0]).getData()[3]);
        assertEquals(0x6982,f.client.send(0x43,new byte[0]).getSW());
        assertEquals(0x63C2,f.client.send(0x20,CardFixture.TEMP).getSW());
        assertEquals(0x9000,f.client.send(0x20,pin).getSW());
        assertArrayEquals(f.profile,f.client.readBlob(false,f.profile.length));
        assertArrayEquals(f.photo,f.client.readBlob(true,f.photo.length));
    }
    @Test void defaultUnlockDoesNotExposePhotoOrMetadataAndResetCannotSkipFirstChange() throws Exception {
        CardFixture f=new CardFixture();f.issue();
        for(int command:new int[]{0x33,0x43,0x44,0x51,0x52}) {
            assertEquals(0x9000,f.client.send(0x20,CardFixture.TEMP).getSW());
            assertEquals(0x6982,f.client.send(command,new byte[command==0x51?32:command==0x52?65:0]).getSW());
        }
        f.reset();assertEquals(1,f.client.send(0x10,new byte[0]).getData()[1]);
        assertEquals(0x6982,f.client.send(0x33,new byte[0]).getSW());
    }
    @Test void sameDefaultStillCreatesIndependentSaltMasterKeyCardSecretAndRsa() throws Exception {
        CardFixture first=new CardFixture();first.issue();first.client.send(0x20,CardFixture.TEMP);
        Object a=PersistenceTest.field(first.runtime.lookupApplet(first.aid).getApplet(),"crypto");
        byte[] master=((byte[])PersistenceTest.field(a,"mk")).clone();
        byte[] salt=((byte[])PersistenceTest.field(a,"salt0")).clone();
        byte[] wrapped=((byte[])PersistenceTest.field(a,"wrapped0")).clone();
        javacard.security.HMACKey secret=(javacard.security.HMACKey)PersistenceTest.field(a,"secret");
        byte[] secretBytes=new byte[32];secret.getKey(secretBytes,(short)0);
        byte[] rsa=first.client.cardPublicKey().getEncoded();
        CardFixture second=new CardFixture();second.issue();second.client.send(0x20,CardFixture.TEMP);
        Object b=PersistenceTest.field(second.runtime.lookupApplet(second.aid).getApplet(),"crypto");
        assertFalse(Arrays.equals(master,(byte[])PersistenceTest.field(b,"mk")));
        assertFalse(Arrays.equals(salt,(byte[])PersistenceTest.field(b,"salt0")));
        assertFalse(Arrays.equals(wrapped,(byte[])PersistenceTest.field(b,"wrapped0")));
        byte[] otherSecret=new byte[32];((javacard.security.HMACKey)PersistenceTest.field(b,"secret")).getKey(otherSecret,(short)0);
        assertFalse(Arrays.equals(secretBytes,otherSecret));
        assertFalse(Arrays.equals(rsa,second.client.cardPublicKey().getEncoded()));
    }
}

package vn.edu.smartcard;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import java.security.*;
import java.util.Arrays;
import javax.smartcardio.ResponseAPDU;
import vn.edu.smartcard.host.CardClient;

class SecurityTest {
    private CardFixture f;
    @BeforeEach void setup() throws Exception {f=new CardFixture();f.activate();}
    @Test void cardSignsChallengeAndHostRejectsChangedChallenge() throws Exception {
        byte[] challenge=new byte[32];new SecureRandom().nextBytes(challenge);
        ResponseAPDU signed=f.client.send(0x51,challenge);assertEquals(0x9000,signed.getSW());
        assertTrue(verify((byte)1,challenge,signed.getData()));challenge[0]^=1;
        assertFalse(verify((byte)1,challenge,signed.getData()));
        byte[] bad=signed.getData();bad[5]^=1;assertFalse(verify((byte)1,challenge,bad));
    }
    @Test void eachTransactionNeedsFreshPinAndSignatureBindsEveryField() throws Exception {
        byte[] transaction=new byte[65];new SecureRandom().nextBytes(transaction);transaction[16]=1;
        ResponseAPDU r=f.client.send(0x52,transaction);assertEquals(0x9000,r.getSW());assertTrue(verify((byte)2,transaction,r.getData()));
        for(int index:new int[]{0,16,17,33}) {byte[] changed=transaction.clone();changed[index]^=1;assertFalse(verify((byte)2,changed,r.getData()));}
        assertEquals(0x6982,f.client.send(0x52,transaction).getSW());
        assertEquals(0x9000,f.client.send(0x20,CardFixture.PIN).getSW());
        assertEquals(0x9000,f.client.send(0x52,transaction).getSW());
    }
    @Test void loginAuthenticationDoesNotGrantTheNextTransaction() throws Exception {
        assertEquals(0x9000,f.client.send(0x51,new byte[32]).getSW());
        byte[] transaction=new byte[65];transaction[16]=1;
        assertEquals(0x6982,f.client.send(0x52,transaction).getSW());
        f.client.send(0x20,CardFixture.PIN);assertEquals(0x9000,f.client.send(0x52,transaction).getSW());
    }
    @ParameterizedTest @ValueSource(ints={0x23,0x7F}) void logoutAndErrorsClearAuthentication(int ins) throws Exception {
        f.client.send(ins,new byte[0]);assertEquals(0x6982,f.client.send(0x33,new byte[0]).getSW());
    }
    @Test void resetClearsSessionButPreservesEncryptedData() throws Exception {
        f.reset();assertEquals(0x6982,f.client.send(0x33,new byte[0]).getSW());
        f.client.send(0x20,CardFixture.PIN);assertArrayEquals(f.photo,f.client.readBlob(true,f.photo.length));
    }
    @Test void deselectClearsSession() throws Exception {
        assertEquals(0x9000,f.client.select().getSW());
        assertEquals(0x6982,f.client.send(0x51,new byte[32]).getSW());
    }
    @Test void lockAndUnlockNeedIssuerProofAndDoNotResetPinTries() throws Exception {
        assertEquals(0x6982,f.client.send(3,new byte[0]).getSW());
        assertEquals(0x9000,f.admin(3,new byte[0]).getSW());
        assertEquals(0x6985,f.client.send(0x20,CardFixture.PIN).getSW());
        assertEquals(0x6985,f.client.send(0x33,new byte[0]).getSW());
        assertEquals(0x6982,f.client.send(4,new byte[0]).getSW());
        assertEquals(0x9000,f.admin(4,new byte[0]).getSW());
        assertEquals(0x6982,f.client.send(0x33,new byte[0]).getSW());
        assertEquals(0x9000,f.client.send(0x20,CardFixture.PIN).getSW());
    }
    @Test void blockedPinCannotBeRestoredByAdministrativeUnlock() throws Exception {
        for(int i=0;i<3;i++)f.client.send(0x20,CardFixture.TEMP);
        assertEquals(0x9000,f.admin(3,new byte[0]).getSW());
        assertEquals(0x6983,f.admin(4,new byte[0]).getSW());
    }
    @Test void issuerProofCannotBeReplayed() throws Exception {
        byte[] proof=authorize(3,new byte[0],f.issuer.getPrivate());
        assertEquals(0x9000,f.client.send(3,new byte[0]).getSW());
        assertEquals(0x6982,f.client.send(0x71,proof).getSW());
    }
    @Test void grantIsConsumedByTheVeryNextCommand() throws Exception {
        authorize(3,new byte[0],f.issuer.getPrivate());f.client.send(0x10,new byte[0]);
        assertEquals(0x6982,f.client.send(3,new byte[0]).getSW());
    }
    @Test void issuerProofCannotAuthorizeDifferentPayload() throws Exception {
        byte[] begin={0,32};authorize(0x40,begin,f.issuer.getPrivate());
        assertEquals(0x6982,f.client.send(0x40,new byte[]{0,33}).getSW());
    }
    @Test void wrongIssuerCannotAuthenticateAndNonceIsSingleUse() throws Exception {
        byte[] request=request(3,new byte[0]);byte[] nonce=f.client.send(0x70,request).getData();
        byte[] signature=proof(request,nonce,CardClient.issuerKey().getPrivate());
        assertEquals(0x6982,f.client.send(0x71,signature).getSW());
        assertEquals(0x6982,f.client.send(0x71,proof(request,nonce,f.issuer.getPrivate())).getSW());
    }
    @Test void cardsHaveDistinctIdentityKeys() throws Exception {
        PublicKey first=f.client.cardPublicKey();CardFixture other=new CardFixture();other.issue();
        assertFalse(Arrays.equals(first.getEncoded(),other.client.cardPublicKey().getEncoded()));
    }
    private boolean verify(byte purpose,byte[] data,byte[] signed) throws Exception {
        Signature v=Signature.getInstance("SHA256withRSA");v.initVerify(f.client.cardPublicKey());
        v.update(new byte[]{0x45,0x51,1,purpose});v.update("SC-20261228-000001".getBytes(java.nio.charset.StandardCharsets.US_ASCII));v.update(data);return v.verify(signed);
    }
    private static byte[] request(int ins,byte[] data) throws Exception {byte[] r=new byte[35];r[0]=(byte)ins;System.arraycopy(MessageDigest.getInstance("SHA-256").digest(data),0,r,3,32);return r;}
    private static byte[] proof(byte[] request,byte[] nonce,PrivateKey issuer) throws Exception {Signature s=Signature.getInstance("SHA256withECDSA");s.initSign(issuer);s.update(new byte[]{0x45,0x51,0x41,0x44,0x4D,0x49,0x4E,1});s.update(nonce);s.update(request);return s.sign();}
    private byte[] authorize(int ins,byte[] data,PrivateKey issuer) throws Exception {
        byte[] r=request(ins,data),signature=proof(r,f.client.send(0x70,r).getData(),issuer);
        assertEquals(0x9000,f.client.send(0x71,signature).getSW());return signature;
    }
}

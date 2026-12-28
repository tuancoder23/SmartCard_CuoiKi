package vn.edu.smartcard;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class PinManagementTest {
    private CardFixture f;
    @BeforeEach void setup() throws Exception {f=new CardFixture();f.issue();}
    @Test void temporaryPinOnlyAllowsChangeAndNewPinRequiresReauthentication() throws Exception {
        assertEquals(1,f.client.send(0x20,CardFixture.TEMP).getData()[0]);
        assertEquals(0x6982,f.client.send(0x33,new byte[0]).getSW());
        assertEquals(0x9000,f.client.send(0x20,CardFixture.TEMP).getSW());
        assertEquals(0x9000,f.client.send(0x21,CardFixture.PIN).getSW());
        assertEquals(0x6982,f.client.send(0x33,new byte[0]).getSW());
        assertEquals(0x63C2,f.client.send(0x20,CardFixture.TEMP).getSW());
        assertEquals(0x9000,f.client.send(0x20,CardFixture.PIN).getSW());
        assertArrayEquals(f.profile,f.client.readBlob(false,f.profile.length));
        assertArrayEquals(f.photo,f.client.readBlob(true,f.photo.length));
    }
    @Test void threeWrongPinsBlockAcrossReset() throws Exception {
        assertEquals(0x63C2,f.client.send(0x20,CardFixture.PIN).getSW());f.client.select();f.reset();
        assertEquals(0x63C1,f.client.send(0x20,CardFixture.PIN).getSW());f.reset();
        assertEquals(0x63C0,f.client.send(0x20,CardFixture.PIN).getSW());f.reset();
        assertEquals(0x6983,f.client.send(0x20,CardFixture.TEMP).getSW());
        assertEquals(0,f.client.send(0x22,new byte[0]).getData()[0]);
    }
    @Test void correctPinRestoresRetriesBeforeBlock() throws Exception {
        f.client.send(0x20,CardFixture.PIN);f.client.send(0x20,CardFixture.PIN);
        assertEquals(0x9000,f.client.send(0x20,CardFixture.TEMP).getSW());
        assertEquals(3,f.client.send(0x22,new byte[0]).getData()[0]);
    }
    @Test void malformedAndUnchangedPinsAreRejected() throws Exception {
        assertEquals(0x6A80,f.client.send(0x20,"12345".getBytes()).getSW());
        assertEquals(0x6A80,f.client.send(0x20,"12x456".getBytes()).getSW());
        f.client.send(0x20,CardFixture.TEMP);
        assertEquals(0x6A80,f.client.send(0x21,CardFixture.TEMP).getSW());
    }
    @Test void changePinNeedsVerifiedOldPin() throws Exception {
        assertEquals(0x6982,f.client.send(0x21,CardFixture.PIN).getSW());
    }
    @Test void temporaryPinCannotSignLoginOrTransaction() throws Exception {
        f.client.send(0x20,CardFixture.TEMP);
        assertEquals(0x6982,f.client.send(0x51,new byte[32]).getSW());
        f.client.send(0x20,CardFixture.TEMP);
        assertEquals(0x6982,f.client.send(0x52,new byte[65]).getSW());
    }
}

package vn.edu.smartcard;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class IssuanceTest {
    @ParameterizedTest @ValueSource(strings={"SC-20260229-000001","SC-20261301-000001","XX-20261228-000001","SC-20261228-00000X"})
    void invalidCardIdIsRejected(String id) throws Exception {
        CardFixture f=new CardFixture();assertEquals(0x6A80,f.admin(1,(id+"123456").getBytes()).getSW());
    }
    @Test void cardIdCannotBeChangedOrCardReissuedWhenActive() throws Exception {
        CardFixture f=new CardFixture();f.issue();
        assertEquals("SC-20261228-000001",new String(f.client.send(0x11,new byte[0]).getData(),java.nio.charset.StandardCharsets.US_ASCII));
        assertEquals(0x6985,f.admin(1,"SC-20261228-000002123456".getBytes()).getSW());
    }
    @Test void unauthenticatedReadsFail() throws Exception {
        CardFixture f=new CardFixture();f.issue();
        assertEquals(0x6982,f.client.send(0x33,new byte[0]).getSW());
        assertEquals(0x6982,f.client.send(0x43,new byte[0]).getSW());
    }
    @Test void unissuedCardDoesNotExposeIdentityOrData() throws Exception {
        CardFixture f=new CardFixture();
        for(int ins:new int[]{0x11,0x33,0x43,0x50})assertEquals(0x6985,f.client.send(ins,new byte[0]).getSW());
    }
    @Test void protocolRejectsUnknownClaInsAndInvalidParameters() throws Exception {
        CardFixture f=new CardFixture();
        assertEquals(0x6E00,FirstSliceTest.sw(f.sim.transmitCommand(new byte[]{(byte)0x81,0x10,0,0,0})));
        assertEquals(0x6D00,f.client.send(0x7F,new byte[0]).getSW());
        assertEquals(0x6A86,f.client.send(0x10,1,0,new byte[0]).getSW());
        assertEquals(0x6700,f.client.send(0x10,new byte[]{1}).getSW());
    }
}

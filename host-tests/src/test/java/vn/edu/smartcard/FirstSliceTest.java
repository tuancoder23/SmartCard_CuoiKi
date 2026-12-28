package vn.edu.smartcard;

import com.licel.jcardsim.base.Simulator;
import javacard.framework.AID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FirstSliceTest {
    @Test void newCardReportsUnissuedAndRejectsUserAuthentication() throws Exception {
        Simulator sim = new CardFixture().sim;
        byte[] status = sim.transmitCommand(new byte[]{(byte)0x80,0x10,0,0,0});
        assertEquals(0, status[0]);
        assertEquals(0x9000, sw(status));
        assertEquals(0x6985, sw(sim.transmitCommand(new byte[]{(byte)0x80,0x20,0,0,6,49,50,51,52,53,54})));
    }
    @Test void cardCannotBeIssuedWithoutIssuerProof() throws Exception {
        CardFixture f=new CardFixture();
        assertEquals(0x6982,f.client.send(1,"SC-20261228-000001123456".getBytes()).getSW());
    }
    @Test void issuanceRequiresCompleteProfileAndPhoto() throws Exception {
        CardFixture f=new CardFixture();
        assertEquals(0x9000,f.admin(1,"SC-20261228-000001123456".getBytes()).getSW());
        assertEquals(0x6985,f.admin(2,new byte[0]).getSW());
    }
    static int sw(byte[] b) { return ((b[b.length-2]&255)<<8)|(b[b.length-1]&255); }
}

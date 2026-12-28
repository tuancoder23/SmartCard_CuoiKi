package vn.edu.smartcard;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import vn.edu.smartcard.host.*;
class HostToolTest {
    @Test void manualHostToolFlowWorksThroughTheSameTransportContract() throws Exception {
        CardFixture f=new CardFixture();CardTool.smoke(f.client,f.issuer.getPrivate(),"SC-20261228-000099");
        byte[] status=f.client.send(0x10,new byte[0]).getData();assertEquals(2,status[0]);assertEquals(0,status[1]);assertEquals(0,status[3]);
        assertThrows(IllegalStateException.class,() -> CardTool.smoke(f.client,f.issuer.getPrivate(),"SC-20261228-000100"));
    }
}

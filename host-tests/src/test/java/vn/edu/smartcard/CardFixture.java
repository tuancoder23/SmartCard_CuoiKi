package vn.edu.smartcard;
import com.licel.jcardsim.base.Simulator;
import com.licel.jcardsim.base.SimulatorRuntime;
import javacard.framework.AID;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import javax.smartcardio.ResponseAPDU;
import vn.edu.smartcard.host.CardClient;

final class CardFixture {
    final SimulatorRuntime runtime=new SimulatorRuntime();
    final Simulator sim=new Simulator(runtime);
    final KeyPair issuer=CardClient.issuerKey();
    final CardClient client=new CardClient(sim::transmitCommand);
    final AID aid=new AID(CardClient.AID,(short)0,(byte)CardClient.AID.length);
    static final byte[] TEMP="123456".getBytes(StandardCharsets.US_ASCII), PIN="654321".getBytes(StandardCharsets.US_ASCII);
    final byte[] profile=CardClient.profile("Nguyễn Văn An");
    final byte[] photo=new byte[1000];
    CardFixture() throws Exception {
        byte[] params=CardClient.installation(issuer.getPublic());
        sim.installApplet(aid,EquipmentCard.class,params,(short)0,(byte)params.length);sim.selectApplet(aid);
        new java.security.SecureRandom().nextBytes(photo);
    }
    ResponseAPDU admin(int ins,byte[] data) throws Exception {return client.admin(ins,data,issuer.getPrivate());}
    void issue() throws Exception {
        CardClient.requireSuccess(admin(1,"SC-20261228-000001123456".getBytes(StandardCharsets.US_ASCII)));
        client.writeBlob(false,false,profile,issuer.getPrivate());client.writeBlob(true,false,photo,issuer.getPrivate());
        CardClient.requireSuccess(admin(2,new byte[0]));
    }
    void activate() throws Exception {issue();CardClient.requireSuccess(client.send(0x20,TEMP));CardClient.requireSuccess(client.send(0x21,PIN));CardClient.requireSuccess(client.send(0x20,PIN));}
    void reset() {sim.reset();sim.selectApplet(aid);}
}

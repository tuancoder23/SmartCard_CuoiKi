package vn.edu.smartcard.student;
import vn.edu.smartcard.EquipmentCard;
import vn.edu.smartcard.host.CardClient;
import vn.edu.smartcard.student.smartcard.CardReaders;
import com.licel.jcardsim.base.*;
import javacard.framework.AID;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;

/** Issuer and simulator exist exclusively in test source. */
final class TestDevice implements CardReaders {
 final Simulator sim=new Simulator(new SimulatorRuntime());final KeyPair issuer=CardClient.issuerKey();final AID aid=new AID(CardClient.AID,(short)0,(byte)8);
 final String label="SC-20261229-000001";final byte[] profile=CardClient.profile("Nguyễn Thị Ánh"),photo;final List<Integer> commands=Collections.synchronizedList(new ArrayList<>());final List<String> threads=Collections.synchronizedList(new ArrayList<>());
 volatile boolean present=true,hasReader=true,busy,wrongApplet;volatile long removalVersion;int closed;String closeThread;long delayMillis;int dropResponseIns=-1;long expireIdleMillis,lastExchange;
 TestDevice()throws Exception{byte[] install=CardClient.installation(issuer.getPublic());sim.installApplet(aid,EquipmentCard.class,install,(short)0,(byte)install.length);sim.selectApplet(aid);var image=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(96,96,BufferedImage.TYPE_INT_RGB),"jpeg",image);photo=image.toByteArray();}
 synchronized byte[] exchange(byte[] command)throws Exception{commands.add(command[1]&255);threads.add(Thread.currentThread().getName());long now=System.nanoTime();if(expireIdleMillis>0&&lastExchange>0&&now-lastExchange>java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(expireIdleMillis)){sim.reset();throw new javax.smartcardio.CardException("SCARD_W_RESET_CARD after idle transaction");}lastExchange=now;if(!present)throw new javax.smartcardio.CardException("test card removed");if(delayMillis>0)Thread.sleep(delayMillis);if(wrongApplet)return new byte[]{0x6A,(byte)0x82};byte[] result=sim.transmitCommand(command);if((command[1]&255)==dropResponseIns){dropResponseIns=-1;throw new javax.smartcardio.CardException("Test response lost after execution");}return result;}
 public List<Reader> readers(){return hasReader?List.of(new Reader("Test reader",present)):List.of();}
 public CardClient open(String name)throws Exception{if(busy)throw new javax.smartcardio.CardException("test busy");return new CardClient(this::exchange,()->{closed++;closeThread=Thread.currentThread().getName();});}
 public boolean wasRemoved(String name){return false;}
 CardClient direct(){return new CardClient(sim::transmitCommand);}
 void issue()throws Exception{CardClient c=direct();CardClient.requireSuccess(c.admin(1,(label+"123456").getBytes(StandardCharsets.US_ASCII),issuer.getPrivate()));c.writeBlob(false,false,profile,issuer.getPrivate());c.writeBlob(true,false,photo,issuer.getPrivate());CardClient.requireSuccess(c.admin(2,new byte[0],issuer.getPrivate()));}
 void activate()throws Exception{issue();CardClient c=direct();CardClient.requireSuccess(c.send(0x20,CardClient.defaultPin()));CardClient.requireSuccess(c.send(0x21,"000012".getBytes(StandardCharsets.US_ASCII)));}
}

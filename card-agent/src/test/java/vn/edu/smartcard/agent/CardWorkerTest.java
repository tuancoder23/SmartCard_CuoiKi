package vn.edu.smartcard.agent;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import vn.edu.smartcard.EquipmentCard;
import vn.edu.smartcard.host.*;
import com.licel.jcardsim.base.*;
import javacard.framework.AID;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.concurrent.*;
import static vn.edu.smartcard.agent.AgentProtocol.*;

class CardWorkerTest {
    @Test void slowProgressHttpDoesNotLetExclusiveTransactionExpire()throws Exception{
        var exchanged=new java.util.concurrent.atomic.AtomicLong(System.nanoTime());
        var owners=new ArrayList<String>();
        CardReaders timed=new CardReaders(){public List<Reader> list(){return List.of(new Reader("test reader",true));}public CardClient open(String name){return new CardClient(command->{long now=System.nanoTime();if(now-exchanged.get()>TimeUnit.SECONDS.toNanos(5))throw new javax.smartcardio.CardException("simulated exclusive idle reset");exchanged.set(now);owners.add(Thread.currentThread().getName());return sim.transmitCommand(command);});}};
        CardWorker safe=new CardWorker(timed,issuer.getPrivate(),()->null,receipts);
        assertTrue(safe.execute(issue,p->{if(p.stage().equals("INITIALIZED"))Thread.sleep(6000);}).success());
        assertTrue(owners.stream().allMatch(Thread.currentThread().getName()::equals));
    }
    @Test void pinPromptDoesNotHoldExclusiveCardConnection()throws Exception{
        issue();activate();String fp=fingerprint();var held=new java.util.concurrent.atomic.AtomicBoolean();
        CardReaders guarded=new CardReaders(){public List<Reader> list(){return List.of(new Reader("test reader",true));}public CardClient open(String name){held.set(true);return new CardClient(sim::transmitCommand,()->held.set(false));}};
        CardWorker safe=new CardWorker(guarded,issuer.getPrivate(),()->{assertFalse(held.get(),"Human PIN entry must not hold a Windows exclusive transaction");return "654321".getBytes();},receipts);
        assertTrue(safe.execute(operation("SYNC_PROFILE",fp),progress::add).success());
        assertFalse(held.get());
    }
    @TempDir Path receipts;
    KeyPair issuer;Simulator sim;CardClient client;CardReaders readers;CardWorker worker;Claim issue;
    final List<Progress> progress=new ArrayList<>();
    @BeforeEach void setup()throws Exception{
        issuer=CardClient.issuerKey();sim=new Simulator(new SimulatorRuntime());AID aid=new AID(CardClient.AID,(short)0,(byte)8);byte[] params=CardClient.installation(issuer.getPublic());sim.installApplet(aid,EquipmentCard.class,params,(short)0,(byte)params.length);sim.selectApplet(aid);client=new CardClient(sim::transmitCommand);
        readers=new CardReaders(){public List<Reader> list(){return List.of(new Reader("test reader",true));}public CardClient open(String name)throws Exception{if(!name.equals("test reader"))throw new CardWorker.Failure("NO_READER");return client;}};
        worker=new CardWorker(readers,issuer.getPrivate(),()->"654321".getBytes(java.nio.charset.StandardCharsets.US_ASCII),receipts);
        ByteArrayOutputStream image=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB),"png",image);
        issue=new Claim(UUID.randomUUID().toString(),"ISSUE","test reader","operation-nonce","SC-20261228-000001",null,Base64.getEncoder().encodeToString(CardClient.profile("Student test")),Base64.getEncoder().encodeToString(image.toByteArray()),2);
    }
    Claim operation(String op,String fingerprint)throws Exception{return new Claim(UUID.randomUUID().toString(),op,"test reader","nonce",issue.cardLabel(),fingerprint,issue.profileTlvBase64(),issue.photoBase64(),2);}
    Result issue()throws Exception{return worker.execute(issue,progress::add);}
    String fingerprint()throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(client.cardPublicKey().getEncoded()));}
    void activate()throws Exception{CardClient.requireSuccess(client.send(0x20,CardClient.defaultPin()));CardClient.requireSuccess(client.send(0x21,"654321".getBytes()));}
    @Test void realAppletIssuanceWritesProfilePhotoAndRequiresFirstPinChange()throws Exception{
        Result result=issue();assertTrue(result.success());assertEquals("02010300",result.chipStatus());assertEquals(3,progress.size());assertEquals("INITIALIZED",progress.get(0).stage());assertNotNull(result.publicKey());
        assertEquals(0x9000,client.send(0x20,CardClient.defaultPin()).getSW());assertEquals(0x6982,client.send(0x33,new byte[0]).getSW());activate();assertEquals(0x9000,client.send(0x20,"654321".getBytes()).getSW());assertArrayEquals(Base64.getDecoder().decode(issue.profileTlvBase64()),client.readBlob(false,Base64.getDecoder().decode(issue.profileTlvBase64()).length));
        byte[] meta=client.send(0x44,new byte[0]).getData();int length=(meta[0]&255)*256+(meta[1]&255);assertTrue(length>0&&length<=4096);assertNotNull(ImageIO.read(new java.io.ByteArrayInputStream(client.readBlob(true,length))));
    }
    @Test void inspectSelectsAppletAndReportsUnissuedWithoutKey()throws Exception{Result r=worker.execute(operation("INSPECT",null),progress::add);assertEquals("00000000",r.chipStatus());assertNull(r.publicKey());assertNull(r.cardLabel());}
    @Test void alreadyIssuedCardIsNeverReinitialized()throws Exception{issue();byte[] key=client.cardPublicKey().getEncoded();var error=assertThrows(CardWorker.Failure.class,()->worker.execute(issue,progress::add));assertEquals("CARD_ALREADY_ISSUED",error.code);assertArrayEquals(key,client.cardPublicKey().getEncoded());}
    @Test void noReaderIsReported()throws Exception{Claim bad=new Claim(issue.id(),"INSPECT","missing",issue.nonce(),null,null,null,null,0);assertEquals("NO_READER",assertThrows(CardWorker.Failure.class,()->worker.execute(bad,progress::add)).code);}
    @Test void absentCardIsReported()throws Exception{CardReaders empty=new CardReaders(){public List<Reader> list(){return List.of(new Reader("test reader",false));}public CardClient open(String name)throws Exception{throw new CardWorker.Failure("CARD_ABSENT");}};assertEquals("CARD_ABSENT",assertThrows(CardWorker.Failure.class,()->new CardWorker(empty,issuer.getPrivate(),()->null,receipts).execute(issue,progress::add)).code);}
    @Test void wrongAppletIsRejectedBeforePersonalization()throws Exception{CardReaders wrong=new CardReaders(){public List<Reader> list(){return List.of();}public CardClient open(String name){return new CardClient(command->new byte[]{0x6A,(byte)0x82});}};assertEquals("WRONG_APPLET",assertThrows(CardWorker.Failure.class,()->new CardWorker(wrong,issuer.getPrivate(),()->null,receipts).execute(issue,progress::add)).code);}
    @Test void lockAndUnlockRequireMatchingIdentity()throws Exception{issue();assertEquals("03010300",worker.execute(operation("LOCK_CHIP",fingerprint()),progress::add).chipStatus());assertEquals("02010300",worker.execute(operation("UNLOCK_CHIP",fingerprint()),progress::add).chipStatus());}
    @Test void switchedCardFingerprintIsRejected()throws Exception{issue();assertEquals("CARD_MISMATCH",assertThrows(CardWorker.Failure.class,()->worker.execute(operation("LOCK_CHIP","00".repeat(32)),progress::add)).code);}
    @Test void reconciliationOnlyReadsFinalizedMatchingCard()throws Exception{issue();assertTrue(worker.execute(operation("RECONCILE_ISSUANCE",fingerprint()),progress::add).success());assertEquals(3,progress.size());}
    @Test void partialWriteIsNeverMarkedSuccessfulOrAutomaticallyResumed()throws Exception{assertThrows(Exception.class,()->worker.execute(issue,p->{throw new java.io.IOException("test disconnect");}));assertEquals(1,client.send(0x10,new byte[0]).getData()[0]);assertEquals("PARTIAL_ISSUANCE",assertThrows(CardWorker.Failure.class,()->worker.execute(operation("RECONCILE_ISSUANCE",fingerprint()),progress::add)).code);assertEquals("CARD_ALREADY_ISSUED",assertThrows(CardWorker.Failure.class,()->worker.execute(issue,progress::add)).code);}
    @Test void publicReceiptDoesNotPersistDefaultPinOrOperationNonce()throws Exception{issue();String receipt=Files.readString(receipts.resolve(issue.id()+".receipt"));assertFalse(receipt.contains("123456"));assertFalse(receipt.contains(issue.nonce()));assertTrue(receipt.startsWith(issue.cardLabel()));assertEquals(3,receipt.lines().count());}
    @Test void arbitraryApduOrSigningOperationIsRejected()throws Exception{Claim bad=operation("SIGN",null);assertEquals("AGENT_FAILURE",assertThrows(CardWorker.Failure.class,()->worker.execute(bad,progress::add)).code);assertEquals(0,client.send(0x10,new byte[0]).getData()[0]);}
    @Test void profileSyncNeverBypassesFirstPinChange()throws Exception{issue();assertEquals("FIRST_PIN_CHANGE_REQUIRED",assertThrows(CardWorker.Failure.class,()->worker.execute(operation("SYNC_PROFILE",fingerprint()),progress::add)).code);}
    @Test void holderPinSyncPreservesIdentityAndLogsOutAfterWrite()throws Exception{issue();activate();byte[] key=client.cardPublicKey().getEncoded();assertTrue(worker.execute(operation("SYNC_PROFILE",fingerprint()),progress::add).success());assertArrayEquals(key,client.cardPublicKey().getEncoded());assertEquals(0,client.send(0x10,new byte[0]).getData()[3]);assertEquals(0x6982,client.send(0x33,new byte[0]).getSW());}
    @Test void holderPinArrayIsWipedOnFailure()throws Exception{issue();activate();byte[] wrong="111111".getBytes();CardWorker invalid=new CardWorker(readers,issuer.getPrivate(),()->wrong,receipts);assertEquals("HOLDER_PIN_REJECTED",assertThrows(CardWorker.Failure.class,()->invalid.execute(operation("SYNC_PROFILE",fingerprint()),progress::add)).code);assertArrayEquals(new byte[6],wrong);}
    @Test void concurrentWorkIsRejectedWhileFirstCardConnectionIsActive()throws Exception{CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);try(var executor=Executors.newSingleThreadExecutor()){Future<Result> first=executor.submit(()->worker.execute(issue,p->{if(p.stage().equals("INITIALIZED")){entered.countDown();release.await(5,TimeUnit.SECONDS);}}));assertTrue(entered.await(5,TimeUnit.SECONDS));try{assertThrows(CardWorker.Failure.class,()->worker.execute(operation("INSPECT",null),progress::add));}finally{release.countDown();}assertTrue(first.get(5,TimeUnit.SECONDS).success());}}
    @Test void backendChannelRejectsNonTlsRemoteAndCredentialUrls(){assertThrows(IllegalArgumentException.class,()->new BackendChannel("http://example.com/api/v1/agent"));assertThrows(IllegalArgumentException.class,()->new BackendChannel("https://secret@example.com/api/v1/agent"));assertDoesNotThrow(()->new BackendChannel("http://127.0.0.1:8080/api/v1/agent"));}
    @Test void backendChannelHasNoArbitraryOperationRoute()throws Exception{BackendChannel channel=new BackendChannel("http://127.0.0.1:8080/api/v1/agent");assertThrows(IllegalArgumentException.class,()->channel.post("apdu",Map.of(),Object.class));}
}

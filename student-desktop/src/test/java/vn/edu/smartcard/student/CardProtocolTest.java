package vn.edu.smartcard.student;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import vn.edu.smartcard.student.auth.Pin6;
import vn.edu.smartcard.student.model.StudentFailure;
import vn.edu.smartcard.student.smartcard.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;

class CardProtocolTest {
 @Test void slowDiscoveryIntervalStillKeepsExclusiveSessionAlive()throws Exception{device.issue();connect();device.expireIdleMillis=5000;manager.startMonitoring(10000);Thread.sleep(6500);assertNotNull(manager.identity());call(CardProtocol::status);assertFalse(device.commands.contains(0x20));}
 TestDevice device;CardConnectionManager manager;
 @BeforeEach void before()throws Exception{device=new TestDevice();manager=new CardConnectionManager(device);}
 @AfterEach void after(){manager.close();manager.awaitClosed(3000);}
 private CardProtocol.Identity connect()throws Exception{return manager.connect("Test reader").get(5,TimeUnit.SECONDS);}
 private <T>T call(CardConnectionManager.Operation<T> command)throws Exception{return manager.execute(manager.generation(),command).get(5,TimeUnit.SECONDS);}
 private String code(Executable task){try{task.run();fail("Failure expected");return "";}catch(Throwable e){while(e.getCause()!=null)e=e.getCause();assertInstanceOf(StudentFailure.class,e);return ((StudentFailure)e).code();}}
 interface Executable{void run()throws Exception;}
 @Test void noReader(){device.hasReader=false;assertEquals("NO_READER",code(this::connect));}
 @Test void noCard(){device.present=false;assertEquals("CARD_ABSENT",code(this::connect));}
 @Test void wrongApplet(){device.wrongApplet=true;assertEquals("WRONG_APPLET",code(this::connect));assertEquals(1,device.closed);}
 @Test void unissuedIsRejectedWithoutInitialization(){assertEquals("CARD_UNISSUED",code(this::connect));assertFalse(device.commands.contains(1));}
 @Test void readerBusy(){device.busy=true;assertEquals("READER_BUSY",code(this::connect));}
 @Test void metadataAndAllCommandsStayOnOneOwningThread()throws Exception{device.issue();var id=connect();assertEquals(device.label,id.cardId());assertTrue(id.status().mustChangePin());assertEquals(3,id.status().tries());call(CardProtocol::status);manager.disconnect();manager.close();manager.awaitClosed(3000);assertEquals(1,device.closed);assertEquals("student-card-owner",device.closeThread);assertTrue(device.threads.stream().allMatch("student-card-owner"::equals));}
 @Test void defaultPinOnlyPermitsChangeAndNeverSignsLogin()throws Exception{device.issue();connect();assertEquals(Boolean.TRUE,call(c->c.verify("123456".getBytes())));assertEquals("APDU_DENIED",code(()->call(c->c.login(new byte[32]))));assertEquals("APDU_DENIED",code(()->call(CardProtocol::personal)));}
 @Test void firstChangeRequiresExplicitNewVerificationAndKeepsPersonalData()throws Exception{device.issue();connect();call(c->c.verify("123456".getBytes()));call(c->{c.change("000012".getBytes());return null;});assertEquals("APDU_DENIED",code(()->call(CardProtocol::personal)));assertEquals(Boolean.FALSE,call(c->c.verify("000012".getBytes())));var personal=call(CardProtocol::personal);assertEquals("Nguyễn Thị Ánh",personal.profile().fullName());assertArrayEquals(device.photo,personal.photo());assertNotNull(ImageIO.read(new ByteArrayInputStream(personal.photo())));personal.clear();assertArrayEquals(new byte[device.photo.length],personal.photo());}
 @Test void wrongPinsUseRealOwnerPinCountersWithNoAutomaticRetry()throws Exception{device.issue();connect();for(int left=2;left>=0;left--){try{call(c->c.verify("999999".getBytes()));fail();}catch(ExecutionException e){var f=(StudentFailure)e.getCause();assertEquals("PIN_INCORRECT",f.code());assertEquals(left,f.triesRemaining());}}assertEquals(3,device.commands.stream().filter(i->i==0x20).count());assertEquals("PIN_BLOCKED",code(()->call(c->c.verify("123456".getBytes()))));}
 @Test void nonAsciiNeverReachesVerifyApdu()throws Exception{device.issue();connect();assertEquals("PIN_FORMAT",code(()->call(c->c.verify("12x456".getBytes()))));assertFalse(device.commands.contains(0x20));}
 @Test void signatureIsGeneratedByActualAppletAndGrantIsSingleUse()throws Exception{device.activate();connect();byte[] pin="000012".getBytes(),nonce=new byte[32];new SecureRandom().nextBytes(nonce);call(c->c.verify(pin));byte[] signed=call(c->c.login(nonce));Signature check=Signature.getInstance("SHA256withRSA");check.initVerify(device.direct().cardPublicKey());check.update(new byte[]{0x45,0x51,1,1});check.update(device.label.getBytes(StandardCharsets.US_ASCII));check.update(nonce);assertTrue(check.verify(signed));assertEquals("APDU_DENIED",code(()->call(c->c.transaction(new byte[65]))));byte[] context=new byte[65];context[16]=1;call(c->c.verify(pin));assertEquals(256,call(c->c.transaction(context)).length);assertEquals("APDU_DENIED",code(()->call(c->c.transaction(context))));}
 @Test void removalInvalidatesImmediatelyAndDiscardsLateResponse()throws Exception{device.issue();connect();long old=manager.generation();device.delayMillis=200;var pending=manager.execute(old,CardProtocol::status);manager.disconnect();assertFalse(manager.current(old));assertEquals("STALE_SESSION",code(()->pending.get(2,TimeUnit.SECONDS)));}
 @Test void monitorLocksOnRemovalAndSameCardNeedsNewConnection()throws Exception{device.issue();connect();CountDownLatch loss=new CountDownLatch(1);manager.onLoss(s->loss.countDown());manager.startMonitoring(20);long before=manager.generation();device.present=false;assertTrue(loss.await(2,TimeUnit.SECONDS));assertNull(manager.identity());device.present=true;assertFalse(manager.current(before));assertEquals(device.label,connect().cardId());}
 @Test void ownerCannotBeUsedFromFxOrAnotherThread()throws Exception{device.issue();try(CardProtocol protocol=new CardProtocol(device.open("Test reader"))){protocol.connect();var result=CompletableFuture.runAsync(()->{try{protocol.status();}catch(Exception e){throw new CompletionException(e);}});assertInstanceOf(IllegalStateException.class,assertThrows(ExecutionException.class,()->result.get()).getCause());}}
 @ParameterizedTest @ValueSource(strings={"12345","1234567","12x456","１２３４５６"," 12345"}) void pinValidationWipesInvalidInputs(String value){char[] chars=value.toCharArray();assertThrows(StudentFailure.class,()->Pin6.take(chars));assertArrayEquals(new char[chars.length],chars);}
 @Test void changedPinCannotBeDefaultSameOrMismatched(){assertEquals("DEFAULT_PIN_FORBIDDEN",code(()->Pin6.change("000012".getBytes(),"123456".getBytes(),"123456".getBytes())));assertEquals("PIN_UNCHANGED",code(()->Pin6.change("000012".getBytes(),"000012".getBytes(),"000012".getBytes())));assertEquals("PIN_MISMATCH",code(()->Pin6.change(null,"654321".getBytes(),"654322".getBytes())));}
 @Test void malformedTlvIsRejectedRatherThanPartiallyDisplayed(){assertThrows(StudentFailure.class,()->ProfileTlv.decode(new byte[]{1,0,1,(byte)0xFF}));assertThrows(StudentFailure.class,()->ProfileTlv.decode(new byte[]{1,0,99,65}));}
 @Test void monitorReportsInsertionButNeverAuthenticatesAutomatically()throws Exception{device.issue();device.present=false;CountDownLatch missing=new CountDownLatch(1),inserted=new CountDownLatch(1);manager.onReadersChanged(readers->{if(readers.stream().anyMatch(CardReaders.Reader::present))inserted.countDown();else missing.countDown();});manager.startMonitoring(20);assertTrue(missing.await(2,TimeUnit.SECONDS));device.present=true;assertTrue(inserted.await(2,TimeUnit.SECONDS));assertNull(manager.identity());assertFalse(device.commands.contains(0x20));}
 @Test void fullWorkerQueueStillReleasesCardOnItsOwner()throws Exception{device.issue();connect();device.delayMillis=250;manager.execute(manager.generation(),CardProtocol::status);for(int i=0;i<100;i++)manager.readers();assertDoesNotThrow(manager::close);manager.awaitClosed(4000);assertEquals(1,device.closed);assertEquals("student-card-owner",device.closeThread);}
 @Test void idleExclusiveSessionSurvivesWindowsFiveSecondResetWithoutRetryingPin()throws Exception{device.issue();connect();device.expireIdleMillis=5000;manager.startMonitoring(20);Thread.sleep(6200);assertEquals(3,call(CardProtocol::status).tries());assertTrue(device.commands.stream().filter(i->i==0x10).count()>=3);assertFalse(device.commands.contains(0x20));assertTrue(device.threads.stream().allMatch("student-card-owner"::equals));}
}

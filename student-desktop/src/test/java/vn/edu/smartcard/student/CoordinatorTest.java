package vn.edu.smartcard.student;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sun.net.httpserver.*;
import vn.edu.smartcard.student.dto.ApiDtos.Request;
import vn.edu.smartcard.student.api.BackendApi;
import vn.edu.smartcard.student.config.StudentConfig;
import vn.edu.smartcard.student.dto.ApiDtos.*;
import vn.edu.smartcard.student.model.StudentFailure;
import vn.edu.smartcard.student.service.StudentCoordinator;
import vn.edu.smartcard.student.session.SessionManager;
import vn.edu.smartcard.student.smartcard.*;
import java.net.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.security.*;
import java.math.BigDecimal;

/** HTTP boundary fixture uses actual Applet RSA verification, never a fake client signature.
 * Server rules/ownership remain covered separately by Backend/MySQL and full-system tests. */
class CoordinatorTest {
 @Test void userActionQueuesBehindPollingReadInsteadOfBeingDropped()throws Exception{
  login();delayPage=true;var read=service.backgroundPage("equipment",Map.of(),EquipmentRow.class);assertTrue(pageReading.await(3,TimeUnit.SECONDS));
  var action=service.refresh();assertFalse(action.isCompletedExceptionally(),"User action must queue behind the quiet read, not fail BUSY");
  releasePage.countDown();read.get(3,TimeUnit.SECONDS);action.get(3,TimeUnit.SECONDS);assertEquals(SessionManager.Phase.AUTHENTICATED,sessions.snapshot().phase());
 }
 @Test void oldPollingUnauthorizedResponseCannotInvalidateANewConnection()throws Exception{
  login();delayPage=true;pageStatus=401;var read=service.backgroundPage("equipment",Map.of(),EquipmentRow.class);assertTrue(pageReading.await(3,TimeUnit.SECONDS));
  service.logout();var connection=service.connect("Test reader");long generation=sessions.generation();releasePage.countDown();
  assertEquals("SESSION_INVALID",failure(read).code());connection.get(4,TimeUnit.SECONDS);assertEquals(generation,sessions.generation());assertEquals(SessionManager.Phase.PIN_REQUIRED,sessions.snapshot().phase());
 }
 @Test void currentPollingUnauthorizedResponseStillInvalidatesSession()throws Exception{
  login();pageStatus=401;assertEquals("SESSION_INVALID",failure(service.backgroundPage("equipment",Map.of(),EquipmentRow.class)).code());assertNull(sessions.tokenOrNull());assertEquals(SessionManager.Phase.WAITING,sessions.snapshot().phase());
 }
 @Test void scheduledRefreshNeverFlashesForegroundBusy()throws Exception{
  service.shutdown(Duration.ofSeconds(2));var config=new StudentConfig(URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/api"),Duration.ofSeconds(2),Duration.ofMillis(100),Duration.ofSeconds(2));
  service=new StudentCoordinator(new CardConnectionManager(device),new BackendApi(config),sessions,Clock.systemUTC(),config);login();
  var previous=sessions.snapshot().workspace();var observedBusy=new java.util.concurrent.atomic.AtomicBoolean();CountDownLatch refreshed=new CountDownLatch(1);
  sessions.listen(s->{if(s.busy())observedBusy.set(true);if(s.workspace()!=previous)refreshed.countDown();});service.start();
  assertTrue(refreshed.await(5,TimeUnit.SECONDS));assertFalse(observedBusy.get(),"Automatic read polling must not dim/disable the whole UI");
 }
 @Test void backgroundPageReadDoesNotSetForegroundBusy()throws Exception{
  login();var observed=new java.util.concurrent.atomic.AtomicBoolean();sessions.listen(s->{if(s.busy())observed.set(true);});
  service.backgroundPage("equipment",Map.of("page",0),EquipmentRow.class).get(3,TimeUnit.SECONDS);assertFalse(observed.get());
 }
 @Test void closeStillRevokesLoginIssuedAfterShutdownStarts()throws Exception{connect();delayVerify=true;var pending=service.login("000012".getBytes());assertTrue(verifying.await(3,TimeUnit.SECONDS));service.close();releaseVerify.countDown();failure(pending);await(()->logouts.get()==1);assertNull(sessions.tokenOrNull());}
 TestDevice device;HttpServer server;ExecutorService requests;StudentCoordinator service;SessionManager sessions;final ObjectMapper json=new ObjectMapper().registerModule(new JavaTimeModule()).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
 final String student=UUID.randomUUID().toString(),card=UUID.randomUUID().toString(),token="t".repeat(43);final byte[] nonce=new byte[32];
 volatile int workspaceStatus=200,pageStatus=200;volatile boolean failLogout,delayVerify,delayPage;volatile String challengePurpose="BORROW_REQUEST";volatile Instant challengeExpiry;final AtomicInteger logouts=new AtomicInteger(),commits=new AtomicInteger();CountDownLatch verifying=new CountDownLatch(1),releaseVerify=new CountDownLatch(1),pageReading=new CountDownLatch(1),releasePage=new CountDownLatch(1);List<String> bodies=Collections.synchronizedList(new ArrayList<>());
 @BeforeEach void before()throws Exception{
  device=new TestDevice();device.activate();new SecureRandom().nextBytes(nonce);challengeExpiry=Instant.now().plusSeconds(60);server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);requests=Executors.newFixedThreadPool(3);server.setExecutor(requests);server.createContext("/api",this::response);server.start();
  var config=new StudentConfig(URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/api"),Duration.ofSeconds(2),Duration.ofMillis(100),Duration.ofSeconds(20));sessions=new SessionManager();service=new StudentCoordinator(new CardConnectionManager(device),new BackendApi(config),sessions,Clock.systemUTC(),config);
 }
 @AfterEach void after(){releaseVerify.countDown();releasePage.countDown();service.shutdown(Duration.ofSeconds(3));server.stop(0);requests.shutdownNow();}
 private void response(HttpExchange ex)throws java.io.IOException{try{String body=new String(ex.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);bodies.add(body);Object result;int status=200;String path=ex.getRequestURI().getPath();switch(path){
  case "/api/card/auth/challenge" -> result=new Challenge("login","LOGIN",Base64.getEncoder().encodeToString(nonce),Base64.getEncoder().encodeToString(nonce),"",Instant.now().plusSeconds(60),null,null);
  case "/api/card/auth/verify" -> {Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(device.direct().cardPublicKey());verifier.update(new byte[]{0x45,0x51,1,1});verifier.update(device.label.getBytes(java.nio.charset.StandardCharsets.US_ASCII));verifier.update(nonce);if(!verifier.verify(Base64.getDecoder().decode(json.readTree(body).path("signature").asText())))throw new IllegalStateException("Invalid real signature");verifying.countDown();if(delayVerify)releaseVerify.await(4,TimeUnit.SECONDS);result=new Login(token,"ROLE_USER",student,card,Instant.now().plusSeconds(120));}
  case "/api/auth/me" -> result=new Actor("session","USER",student,card,student);
  case "/api/user/views/equipment" -> {pageReading.countDown();if(delayPage)releasePage.await(5,TimeUnit.SECONDS);status=pageStatus;result=status==200?new Page<EquipmentRow>(List.of(),0,20,0):Map.of("code","SESSION_INVALID");}
  case "/api/user/workspace" -> {status=workspaceStatus;result=status==200?workspace():Map.of("code","SESSION_INVALID");}
  case "/api/auth/logout" -> {logouts.incrementAndGet();if(failLogout){ex.close();return;}result=Map.of();}
  case "/api/user/transactions/challenge" -> {byte[] context=new byte[65];context[16]=1;result=new Challenge("tx",challengePurpose,"",Base64.getEncoder().encodeToString(context),"",challengeExpiry,"tx",null);}
  case "/api/user/borrow-requests" -> {commits.incrementAndGet();result=new Request("request",student,card,"equipment","Lab",Instant.now(),Instant.now().plusSeconds(86400),"PENDING",null,null);}
  default -> throw new IllegalStateException("Unexpected contract route "+path);
 }byte[] bytes=json.writeValueAsBytes(result);ex.getResponseHeaders().set("Content-Type","application/json");ex.sendResponseHeaders(status,bytes.length);ex.getResponseBody().write(bytes);
 }catch(Exception e){ex.sendResponseHeaders(500,-1);}finally{ex.close();}}
 private Workspace workspace()throws Exception{String fp=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(device.direct().cardPublicKey().getEncoded()));return new Workspace(new Profile(student,"SV000001","Nguyễn Thị Ánh",LocalDate.of(2004,2,29),"1","CNTT01","Công nghệ thông tin","sv@example.edu.vn","0901234567","ACTIVE",1,"image/jpeg"),new Card(card,device.label,student,"ACTIVE",fp,"F045515549500101",1,false,null),new Dashboard(0,0,0,0,0,BigDecimal.ZERO,new Eligibility(true,List.of(),0,0,3),Instant.now()));}
 private void connect()throws Exception{service.connect("Test reader").get(5,TimeUnit.SECONDS);}
 private void login()throws Exception{connect();service.login("000012".getBytes()).get(5,TimeUnit.SECONDS);}
 private Intent intent(){return new Intent("BORROW_REQUEST","equipment",null,null,"Lab",Instant.now(),Instant.now().plusSeconds(86400));}
 private StudentFailure failure(CompletableFuture<?> future){Throwable e=assertThrows(ExecutionException.class,()->future.get(5,TimeUnit.SECONDS));while(e.getCause()!=null)e=e.getCause();return assertInstanceOf(StudentFailure.class,e);}
 private void await(java.util.function.BooleanSupplier ready)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);while(!ready.getAsBoolean()&&System.nanoTime()<deadline)Thread.sleep(10);assertTrue(ready.getAsBoolean());}
 @Test void actualLoginReadsChipAndNeverTransmitsOrRetainsPin()throws Exception{byte[] pin="000012".getBytes();connect();service.login(pin).get(5,TimeUnit.SECONDS);assertArrayEquals(new byte[6],pin);assertEquals(SessionManager.Phase.AUTHENTICATED,sessions.snapshot().phase());assertEquals("Nguyễn Thị Ánh",sessions.snapshot().personal().profile().fullName());assertTrue(sessions.snapshot().workspace().profile().matches(sessions.snapshot().personal().profile()));assertTrue(bodies.stream().noneMatch(b->b.contains("000012")||b.contains("123456")||b.contains("\"pin\"")));assertFalse(sessions.snapshot().toString().contains(token));}
 @Test void lateLoginCannotRestoreSessionAndIssuedTokenIsRevoked()throws Exception{connect();delayVerify=true;var pending=service.login("000012".getBytes());assertTrue(verifying.await(3,TimeUnit.SECONDS));service.logout();releaseVerify.countDown();assertEquals("STALE_SESSION",failure(pending).code());await(()->logouts.get()==1);assertEquals(SessionManager.Phase.WAITING,sessions.snapshot().phase());assertNull(sessions.tokenOrNull());assertNull(sessions.snapshot().personal());}
 @Test void backendRevocationWipesPhotoAndToken()throws Exception{login();byte[] image=sessions.snapshot().personal().photo();workspaceStatus=401;assertEquals("SESSION_INVALID",failure(service.refresh()).code());assertArrayEquals(new byte[image.length],image);assertNull(sessions.tokenOrNull());assertNull(sessions.snapshot().workspace());}
 @Test void logoutLocksLocallyEvenWhenRemoteLogoutFails()throws Exception{login();failLogout=true;service.logout();assertNull(sessions.tokenOrNull());assertEquals(SessionManager.Phase.WAITING,sessions.snapshot().phase());await(()->sessions.snapshot().message().contains("Chưa xác nhận"));}
 @Test void transactionRequiresFreshPinAndCommitsOnce()throws Exception{login();service.prepare(intent(),"Lab").get(3,TimeUnit.SECONDS);long verifications=device.commands.stream().filter(i->i==0x20).count();byte[] pin="000012".getBytes();service.authorize(pin).get(3,TimeUnit.SECONDS);assertArrayEquals(new byte[6],pin);assertEquals(verifications+1,device.commands.stream().filter(i->i==0x20).count());assertEquals(1,commits.get());assertEquals("VALIDATION",failure(service.authorize("000012".getBytes())).code());assertEquals(1,commits.get());}
 @Test void wrongPurposeNeverReachesCardSigning()throws Exception{login();challengePurpose="RETURN_REQUEST";assertEquals("CHALLENGE_PURPOSE_MISMATCH",failure(service.prepare(intent(),"Lab")).code());assertFalse(device.commands.contains(0x52));}
 @Test void expiredChallengeNeverReachesCardSigning()throws Exception{login();challengeExpiry=Instant.now().minusSeconds(1);assertEquals("CHALLENGE_EXPIRED",failure(service.prepare(intent(),"Lab")).code());assertFalse(device.commands.contains(0x52));}
 @Test void doubleClickCannotStartTwoSignatures()throws Exception{login();service.prepare(intent(),"Lab").get(3,TimeUnit.SECONDS);device.delayMillis=200;var first=service.authorize("000012".getBytes());assertEquals("BUSY",failure(service.authorize("000012".getBytes())).code());first.get(5,TimeUnit.SECONDS);assertEquals(1,commits.get());}
 @Test void normalPinChangeEndsSessionAndNewPinMustBeEnteredAgain()throws Exception{login();service.changePin("000012".getBytes(),"000034".getBytes(),"000034".getBytes()).get(5,TimeUnit.SECONDS);assertEquals(SessionManager.Phase.PIN_REQUIRED,sessions.snapshot().phase());assertNull(sessions.tokenOrNull());service.login("000034".getBytes()).get(5,TimeUnit.SECONDS);assertEquals(SessionManager.Phase.AUTHENTICATED,sessions.snapshot().phase());assertArrayEquals(device.photo,sessions.snapshot().personal().photo());}
 @Test void wrongTransactionPinPreservesActualTriesInErrorAndLocksUi()throws Exception{login();service.prepare(intent(),"Lab").get(3,TimeUnit.SECONDS);assertEquals(2,failure(service.authorize("999999".getBytes())).triesRemaining());assertEquals(SessionManager.Phase.WAITING,sessions.snapshot().phase());assertTrue(sessions.snapshot().message().contains("2 lần thử"));}
 @Test void lostPinChangeResponseIsUnknownAndChangeIsNeverRetried()throws Exception{login();device.dropResponseIns=0x21;assertEquals("CHANGE_OUTCOME_UNKNOWN",failure(service.changePin("000012".getBytes(),"000034".getBytes(),"000034".getBytes())).code());assertEquals(1,device.commands.stream().filter(i->i==0x21).count());assertNull(sessions.tokenOrNull());assertEquals(SessionManager.Phase.WAITING,sessions.snapshot().phase());assertTrue(sessions.snapshot().message().contains("Không tự gửi lại"));}
 @Test void lostVerifyResponseDoesNotTryEitherPinAgain()throws Exception{connect();device.dropResponseIns=0x20;assertEquals("CARD_REMOVED",failure(service.login("000012".getBytes())).code());assertEquals(1,device.commands.stream().filter(i->i==0x20).count());assertNull(sessions.tokenOrNull());}
 @Test void lostPhotoResponseCannotInstallPartialPersonalData()throws Exception{connect();device.dropResponseIns=0x43;assertEquals("CARD_REMOVED",failure(service.login("000012".getBytes())).code());assertNull(sessions.snapshot().personal());assertNull(sessions.tokenOrNull());await(()->logouts.get()==1);}
 @Test void wrongCurrentPinDuringChangeLocksLocalSessionWithActualTries()throws Exception{login();assertEquals(2,failure(service.changePin("999999".getBytes(),"000034".getBytes(),"000034".getBytes())).triesRemaining());assertNull(sessions.tokenOrNull());assertEquals(SessionManager.Phase.WAITING,sessions.snapshot().phase());assertFalse(device.commands.contains(0x21));assertTrue(sessions.snapshot().message().contains("2 lần thử"));}
}

package vn.edu.smartcard.backend;

import com.fasterxml.jackson.databind.*;
import com.licel.jcardsim.base.*;
import com.sun.net.httpserver.*;
import javacard.framework.AID;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.edu.smartcard.EquipmentCard;
import vn.edu.smartcard.agent.*;
import vn.edu.smartcard.host.CardClient;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;

/** TEST SOURCE ONLY. One logical chip is shared by the actual Agent and actual JavaFX UI.
 * There are no activation, signing, borrowing or return service shortcuts. */
public final class StudentSystemFixture {
 private final ObjectMapper json=new ObjectMapper();private final Object device=new Object();
 private final Simulator simulator=new Simulator(new SimulatorRuntime());private final KeyPair issuer=CardClient.issuerKey();
 private final String secret=UUID.randomUUID()+"-"+UUID.randomUUID();private String lease;private boolean present=true;private long removal;
 private AgentLoop agent;
 private StudentSystemFixture()throws Exception{AID aid=new AID(CardClient.AID,(short)0,(byte)CardClient.AID.length);byte[] install=CardClient.installation(issuer.getPublic());simulator.installApplet(aid,EquipmentCard.class,install,(short)0,(byte)install.length);simulator.selectApplet(aid);}
 private JsonNode operation(JsonNode input)throws Exception{synchronized(device){return switch(input.path("operation").asText()){
  case "pair" -> {if(agent!=null)throw new IllegalStateException();var channel=new BackendChannel("http://127.0.0.1:18080/api/v1/agent/");channel.pair(input.path("code").asText());
   CardReaders readers=new CardReaders(){public List<AgentProtocol.Reader> list(){return List.of(new AgentProtocol.Reader("jCardSim TEST ONLY",present));}public CardClient open(String name){if(lease!=null||!present||!name.equals("jCardSim TEST ONLY"))throw new IllegalStateException("Card busy");lease="agent";return new CardClient(command->{synchronized(device){return simulator.transmitCommand(command);}},()->{synchronized(device){lease=null;}});}};
   agent=new AgentLoop(channel,readers,new CardWorker(readers,issuer.getPrivate(),()->{throw new IllegalStateException("No holder PIN in fixture");},Path.of(".tools","phase4-agent-receipts")));yield json.valueToTree(Map.of("paired",true));}
  case "readers" -> json.valueToTree(Map.of("present",present,"removal",removal,"reader","jCardSim TEST ONLY"));
  case "presence" -> {boolean next=input.path("present").asBoolean();if(present&&!next){removal++;simulator.reset();}present=next;yield json.valueToTree(Map.of("present",present,"removal",removal));}
  case "open" -> {if(!present||lease!=null||!input.path("reader").asText().equals("jCardSim TEST ONLY"))throw new IllegalStateException("Card unavailable");lease=UUID.randomUUID().toString();yield json.valueToTree(Map.of("lease",lease,"removal",removal));}
  case "apdu" -> {checkLease(input);if(!present)throw new IllegalStateException("Removed");byte[] command=Base64.getDecoder().decode(input.path("command").asText());if(command.length<4||command.length>270)throw new IllegalArgumentException();int cla=command[0]&255,ins=command[1]&255;
   if(!((cla==0&&ins==0xA4)||(cla==0x80&&Set.of(0x10,0x11,0x20,0x21,0x22,0x23,0x33,0x43,0x44,0x50,0x51,0x52).contains(ins))))throw new IllegalArgumentException("Student instruction denied");
   try{yield json.valueToTree(Map.of("response",Base64.getEncoder().encodeToString(simulator.transmitCommand(command))));}finally{Arrays.fill(command,(byte)0);}}
  case "close" -> {checkLease(input);lease=null;yield json.createObjectNode();}
  default -> throw new IllegalArgumentException();
 };}}
 private void checkLease(JsonNode input){if(lease==null||lease.equals("agent")||!MessageDigest.isEqual(lease.getBytes(StandardCharsets.US_ASCII),input.path("lease").asText().getBytes(StandardCharsets.US_ASCII)))throw new IllegalStateException("Stale test lease");}
 private void request(HttpExchange ex)throws java.io.IOException{try{
  if(!ex.getRemoteAddress().getAddress().isLoopbackAddress()||!ex.getRequestMethod().equals("POST")||!ex.getRequestURI().getPath().equals("/test-only")||ex.getRequestHeaders().containsKey("Origin")||!"127.0.0.1:18768".equals(ex.getRequestHeaders().getFirst("Host"))||!MessageDigest.isEqual(secret.getBytes(StandardCharsets.US_ASCII),Optional.ofNullable(ex.getRequestHeaders().getFirst("X-Test-Secret")).orElse("").getBytes(StandardCharsets.US_ASCII))){ex.sendResponseHeaders(403,-1);return;}
  byte[] body=ex.getRequestBody().readNBytes(2049);if(body.length>2048){ex.sendResponseHeaders(413,-1);return;}byte[] result;try{result=json.writeValueAsBytes(operation(json.readTree(body)));}finally{Arrays.fill(body,(byte)0);}ex.getResponseHeaders().set("Content-Type","application/json");ex.sendResponseHeaders(200,result.length);ex.getResponseBody().write(result);
 }catch(Exception e){ex.sendResponseHeaders(409,-1);}finally{ex.close();}}
 public static void main(String[] args)throws Exception{
  if(!"true".equals(System.getenv("PHASE4_SYSTEM_TEST")))throw new IllegalStateException("Explicit PHASE4_SYSTEM_TEST=true required");
  String url=System.getenv().getOrDefault("DB_TEST_URL","jdbc:mysql://127.0.0.1:8081/smartcard_equipment_management_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true");if(!url.matches("jdbc:mysql://127\\.0\\.0\\.1:8081/[a-zA-Z0-9_]+_test(\\?.*)?"))throw new IllegalStateException("Dedicated MySQL8 loopback:8081 _test schema required");
  var context=new SpringApplicationBuilder(BackendApplication.class).run("--server.port=18080","--server.address=127.0.0.1","--spring.datasource.url="+url,"--springdoc.api-docs.enabled=true","--springdoc.swagger-ui.enabled=true","--app.scheduler-enabled=false","--app.admin-username=","--app.admin-initial-password=");
  JdbcTemplate jdbc=context.getBean(JdbcTemplate.class);if(!jdbc.queryForObject("SELECT DATABASE()",String.class).endsWith("_test")||!jdbc.queryForObject("SELECT VERSION()",String.class).startsWith("8.")){context.close();throw new IllegalStateException("Wrong test database");}
  String username="phase4-"+UUID.randomUUID().toString().substring(0,8),password=UUID.randomUUID()+"-"+UUID.randomUUID().toString().substring(0,16);jdbc.update("INSERT INTO admin_users(id,row_version,created_at,updated_at,username,password_hash,full_name,status) VALUES (?,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),?,?,?,'ACTIVE')",UUID.randomUUID().toString(),username,context.getBean(PasswordEncoder.class).encode(password),"Phase4 test administrator");
  var fixture=new StudentSystemFixture();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",18768),0);var requests=Executors.newFixedThreadPool(4);server.setExecutor(requests);server.createContext("/test-only",fixture::request);server.start();var polling=Executors.newSingleThreadScheduledExecutor();polling.scheduleWithFixedDelay(()->{try{synchronized(fixture.device){if(fixture.agent!=null)fixture.agent.once();}}catch(Exception e){System.err.println("Test Agent: check job status");}},0,1,TimeUnit.SECONDS);
  Runtime.getRuntime().addShutdownHook(new Thread(()->{polling.shutdownNow();server.stop(0);requests.shutdownNow();context.close();}));
  Path file=Path.of(".tools","phase4-fixture.json");Files.createDirectories(file.getParent());Files.writeString(file,fixture.json.writeValueAsString(Map.of("username",username,"password",password,"testSecret",fixture.secret,"backend","http://127.0.0.1:18080/api/v1")),StandardCharsets.UTF_8);System.out.println("PHASE4 FIXTURE READY: one shared logical Applet; no Student service shortcuts");
 }
}

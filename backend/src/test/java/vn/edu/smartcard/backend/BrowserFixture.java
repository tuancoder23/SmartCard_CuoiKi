package vn.edu.smartcard.backend;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.fasterxml.jackson.databind.*;
import com.licel.jcardsim.base.*;
import javacard.framework.AID;
import vn.edu.smartcard.EquipmentCard;
import vn.edu.smartcard.agent.*;
import vn.edu.smartcard.host.*;
import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;

/** Explicit TEST-ONLY process. Never packaged in the Backend or Agent runtime JAR. */
public final class BrowserFixture {
    private static final String BACKEND="http://127.0.0.1:18080/api/v1";
    private final ObjectMapper json=new ObjectMapper();
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Object device=new Object();
    private final CardClient card;
    private final KeyPair issuer;
    private final String secret=UUID.randomUUID()+"-"+UUID.randomUUID();
    private String studentToken;private volatile AgentLoop loop;
    private final byte[] personalPin="654321".getBytes(StandardCharsets.US_ASCII);
    private BrowserFixture()throws Exception{
        issuer=CardClient.issuerKey();Simulator sim=new Simulator(new SimulatorRuntime());AID aid=new AID(CardClient.AID,(short)0,(byte)8);byte[] install=CardClient.installation(issuer.getPublic());sim.installApplet(aid,EquipmentCard.class,install,(short)0,(byte)install.length);sim.selectApplet(aid);card=new CardClient(sim::transmitCommand);
    }
    private JsonNode call(String path,String token,Object input)throws Exception{
        var request=HttpRequest.newBuilder(URI.create(BACKEND+path)).timeout(Duration.ofSeconds(20)).header("Content-Type","application/json");if(token!=null)request.header("Authorization","Bearer "+token);
        request.POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(input)));var response=http.send(request.build(),HttpResponse.BodyHandlers.ofString());if(response.statusCode()!=200)throw new IllegalStateException("Fixture Backend HTTP "+response.statusCode());return response.body().isBlank()?json.nullNode():json.readTree(response.body());
    }
    private Map<String,String> proof(JsonNode challenge)throws Exception{
        CardClient.requireSuccess(card.send(0x20,personalPin));var signed=card.send(0x52,Base64.getDecoder().decode(challenge.get("apduData").asText()));CardClient.requireSuccess(signed);return Map.of("challengeId",challenge.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(signed.getData()));
    }
    private JsonNode operation(JsonNode input)throws Exception{
        synchronized(device){
            String op=input.path("operation").asText();
            switch(op){
                case "pair" -> {
                    if(loop!=null)throw new IllegalStateException("Already paired");BackendChannel backend=new BackendChannel(BACKEND+"/agent/");backend.pair(input.path("code").asText());
                    CardReaders readers=new CardReaders(){public List<AgentProtocol.Reader> list(){return List.of(new AgentProtocol.Reader("jCardSim TEST ONLY",true));}public CardClient open(String name)throws Exception{if(!name.equals("jCardSim TEST ONLY"))throw new CardWorker.Failure("NO_READER");return card;}};
                    CardWorker worker=new CardWorker(readers,issuer.getPrivate(),()->personalPin.clone(),Path.of(".tools","browser-agent-receipts"));loop=new AgentLoop(backend,readers,worker);return json.valueToTree(Map.of("paired",true));
                }
                case "activate" -> {
                    CardClient.requireSuccess(card.select());CardClient.requireSuccess(card.send(0x20,CardClient.defaultPin()));
                    if(card.send(0x51,new byte[32]).getSW()!=0x6982)throw new IllegalStateException("First PIN gate missing");
                    CardClient.requireSuccess(card.send(0x20,CardClient.defaultPin()));CardClient.requireSuccess(card.send(0x21,personalPin));
                    if(card.send(0x51,new byte[32]).getSW()!=0x6982)throw new IllegalStateException("Reauthentication gate missing");
                    String label=new String(card.send(0x11,new byte[0]).getData(),StandardCharsets.US_ASCII);JsonNode challenge=call("/card/auth/challenge",null,Map.of("cardId",label));CardClient.requireSuccess(card.send(0x20,personalPin));var signature=card.send(0x51,Base64.getDecoder().decode(challenge.get("apduData").asText()));CardClient.requireSuccess(signature);JsonNode result=call("/card/auth/verify",null,Map.of("challengeId",challenge.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(signature.getData())));studentToken=result.get("token").asText();return json.valueToTree(Map.of("cardId",label,"verifiedByBackend",true));
                }
                case "borrow" -> {
                    String equipment=input.path("equipmentId").asText();var challenge=call("/user/transactions/challenge",studentToken,Map.of("purpose","BORROW_REQUEST","equipmentId",equipment,"reason","Browser E2E with actual Applet signature","expectedBorrowAt",Instant.now().toString(),"expectedReturnAt",Instant.now().plusSeconds(172800).toString()));return call("/user/borrow-requests",studentToken,proof(challenge));
                }
                case "handover-proof" -> {
                    var challenge=call("/user/transactions/challenge",studentToken,Map.of("purpose","BORROW_HANDOVER","borrowRequestId",input.path("requestId").asText()));var proof=proof(challenge);call("/user/transactions/"+proof.get("challengeId")+"/authorize",studentToken,proof);return json.valueToTree(Map.of("challengeId",proof.get("challengeId")));
                }
                case "return" -> {
                    var challenge=call("/user/transactions/challenge",studentToken,Map.of("purpose","RETURN_REQUEST","borrowRecordId",input.path("borrowId").asText()));return call("/user/return-requests",studentToken,proof(challenge));
                }
                case "return-proof" -> {
                    var challenge=call("/user/transactions/challenge",studentToken,Map.of("purpose","RETURN_CONFIRMATION","borrowRecordId",input.path("borrowId").asText()));var proof=proof(challenge);call("/user/transactions/"+proof.get("challengeId")+"/authorize",studentToken,proof);return json.valueToTree(Map.of("challengeId",proof.get("challengeId")));
                }
                default -> throw new IllegalArgumentException("Unsupported TEST operation");
            }
        }
    }
    private void request(HttpExchange exchange)throws IOException{
        try{
            if(!exchange.getRemoteAddress().getAddress().isLoopbackAddress() || !exchange.getRequestMethod().equals("POST") || !exchange.getRequestURI().getPath().equals("/test-only") || exchange.getRequestHeaders().containsKey("Origin") || !"127.0.0.1:18766".equals(exchange.getRequestHeaders().getFirst("Host")) || !MessageDigest.isEqual(secret.getBytes(StandardCharsets.US_ASCII),Optional.ofNullable(exchange.getRequestHeaders().getFirst("X-Test-Secret")).orElse("").getBytes(StandardCharsets.US_ASCII))){exchange.sendResponseHeaders(403,-1);return;}
            byte[] body=exchange.getRequestBody().readNBytes(16385);if(body.length>16384){exchange.sendResponseHeaders(413,-1);return;}
            byte[] result=json.writeValueAsBytes(operation(json.readTree(body)));exchange.getResponseHeaders().add("Content-Type","application/json");exchange.sendResponseHeaders(200,result.length);exchange.getResponseBody().write(result);
        }catch(Exception e){byte[] message="{\"code\":\"TEST_FIXTURE_FAILURE\"}".getBytes(StandardCharsets.US_ASCII);exchange.sendResponseHeaders(500,message.length);exchange.getResponseBody().write(message);System.err.println("Browser fixture operation failed: "+e.getClass().getSimpleName());}finally{exchange.close();}
    }
    public static void main(String[] args)throws Exception{
        if(!"true".equals(System.getenv("PHASE3_BROWSER_TEST")))throw new IllegalStateException("Set explicit PHASE3_BROWSER_TEST=true for this test-only executable");
        String url=System.getenv().getOrDefault("DB_TEST_URL","jdbc:mysql://127.0.0.1:8081/smartcard_equipment_management_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true");
        if(!url.matches("jdbc:mysql://127\\.0\\.0\\.1:8081/[a-zA-Z0-9_]+_test(\\?.*)?"))throw new IllegalStateException("Only dedicated MySQL8 loopback:8081 _test schema is permitted");
        var context=new SpringApplicationBuilder(BackendApplication.class).run("--server.port=18080","--server.address=127.0.0.1","--spring.datasource.url="+url,"--springdoc.api-docs.enabled=true","--springdoc.swagger-ui.enabled=true","--app.scheduler-enabled=false","--app.admin-username=","--app.admin-initial-password=");
        JdbcTemplate jdbc=context.getBean(JdbcTemplate.class);if(!jdbc.queryForObject("SELECT DATABASE()",String.class).endsWith("_test") || !jdbc.queryForObject("SELECT VERSION()",String.class).startsWith("8.")){context.close();throw new IllegalStateException("Wrong browser test database");}
        String username="browser-"+UUID.randomUUID().toString().substring(0,8),password=UUID.randomUUID()+"-"+UUID.randomUUID().toString().substring(0,16);
        jdbc.update("INSERT INTO admin_users(id,row_version,created_at,updated_at,username,password_hash,full_name,status) VALUES (?,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),?,?,?,'ACTIVE')",UUID.randomUUID().toString(),username,context.getBean(PasswordEncoder.class).encode(password),"Browser test administrator");
        BrowserFixture fixture=new BrowserFixture();HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",18766),0);server.createContext("/test-only",fixture::request);server.setExecutor(Executors.newCachedThreadPool());server.start();
        var executor=Executors.newSingleThreadScheduledExecutor();executor.scheduleWithFixedDelay(()->{try{synchronized(fixture.device){if(fixture.loop!=null)fixture.loop.once();}}catch(Exception e){System.err.println("Test Agent polling interrupted; inspect job state");}},0,1,TimeUnit.SECONDS);
        Runtime.getRuntime().addShutdownHook(new Thread(()->{executor.shutdownNow();server.stop(0);context.close();}));
        Path output=Path.of(".tools","browser-fixture.json");Files.createDirectories(output.getParent());Files.writeString(output,fixture.json.writeValueAsString(Map.of("username",username,"password",password,"testSecret",fixture.secret,"backend",BACKEND)),StandardCharsets.UTF_8);
        System.out.println("Browser fixture READY: real MySQL8, real Backend, actual Applet/jCardSim, test-only Agent");
    }
}

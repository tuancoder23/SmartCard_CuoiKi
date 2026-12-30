package vn.edu.smartcard.backend;

import org.springframework.boot.test.context.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import com.licel.jcardsim.base.Simulator;
import com.licel.jcardsim.base.SimulatorRuntime;
import javacard.framework.AID;
import vn.edu.smartcard.EquipmentCard;
import vn.edu.smartcard.host.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.card.CardService;
import vn.edu.smartcard.backend.card.CardSignatures;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest @AutoConfigureMockMvc @Import(IntegrationSupport.TestClockConfig.class)
abstract class IntegrationSupport {
    static final String ADMIN="integration-"+UUID.randomUUID().toString().substring(0,8);
    static final String PASSWORD=UUID.randomUUID()+"-"+UUID.randomUUID().toString().substring(0,8);
    static final Instant NOW=Instant.parse("2026-12-28T03:00:00Z");
    static class MutableClock extends Clock {
        volatile Instant now=NOW;public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId zone){return Clock.fixed(now,zone);}public Instant instant(){return now;}void advance(Duration d){now=now.plus(d);}
    }
    @TestConfiguration static class TestClockConfig {@Bean @Primary MutableClock testClock(){return new MutableClock();}}
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r){
        String testUrl=System.getenv().getOrDefault("DB_TEST_URL","jdbc:mysql://127.0.0.1:8081/smartcard_equipment_management_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true");
        if(!testUrl.matches("jdbc:mysql://127\\.0\\.0\\.1:8081/[a-zA-Z0-9_]+_test(\\?.*)?"))throw new IllegalStateException("MySQL8 loopback:8081 dedicated _test schema required before application startup");
        r.add("spring.datasource.url",()->testUrl);
        r.add("spring.datasource.username",()->System.getenv("DB_USERNAME"));r.add("spring.datasource.password",()->System.getenv("DB_PASSWORD"));r.add("app.scheduler-enabled",()->false);r.add("springdoc.api-docs.enabled",()->true);r.add("springdoc.swagger-ui.enabled",()->true);
    }
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired JdbcTemplate jdbc;@Autowired PasswordEncoder encoder;@Autowired MutableClock clock;@Autowired AuthService auth;
    String adminToken;
    @BeforeEach void initialize()throws Exception {
        assertTrue(jdbc.queryForObject("SELECT DATABASE()",String.class).endsWith("_test"),"Tests require a dedicated _test schema");clock.now=NOW;
        String id=UUID.randomUUID().toString();jdbc.update("INSERT INTO admin_users(id,row_version,created_at,updated_at,username,password_hash,full_name,status) VALUES (?,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),?,?,?,'ACTIVE') ON DUPLICATE KEY UPDATE password_hash=VALUES(password_hash),status='ACTIVE'",id,ADMIN,encoder.encode(PASSWORD),"Integration admin");
        jdbc.update("DELETE FROM auth_login_limits WHERE bucket_key=?",AuthService.hash(ADMIN.getBytes(StandardCharsets.UTF_8)));
        adminToken=loginAdmin();
    }
    String loginAdmin()throws Exception{return post("/admin/auth/login",null,Map.of("username",ADMIN,"password",PASSWORD),200).get("token").asText();}
    Actor actor(String token){return auth.resolve(token);}
    JsonNode post(String path,String token,Object body,int expected)throws Exception{return exchange("POST",path,token,body,expected);}
    JsonNode get(String path,String token,int expected)throws Exception{return exchange("GET",path,token,null,expected);}
    JsonNode exchange(String method,String path,String token,Object body,int expected)throws Exception{
        var builder=org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(org.springframework.http.HttpMethod.valueOf(method),"/api/v1"+path);
        if(token!=null)builder.header("Authorization","Bearer "+token);if(body!=null)builder.contentType("application/json").content(json.writeValueAsBytes(body));
        String response=mvc.perform(builder).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);return response.isBlank()?json.nullNode():json.readTree(response);
    }
    String student()throws Exception {
        String code="SV"+UUID.randomUUID().toString().replace("-","").substring(0,10);
        JsonNode row=post("/admin/students",adminToken,Map.of("studentCode",code,"fullName","Nguyễn Văn An","dateOfBirth","2004-02-29","gender","1","className","CNTT01","faculty","Khoa CNTT","email",code+"@example.edu.vn","phoneNumber","0901234567"),201);String id=row.get("id").asText();
        var file=new MockMultipartFile("file","avatar.png","image/png",photo());mvc.perform(multipart("/api/v1/admin/students/"+id+"/photo").file(file).header("Authorization","Bearer "+adminToken)).andExpect(status().isOk());return id;
    }
    static byte[] photo()throws Exception {
        BufferedImage image=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);Random random=new Random(7);for(int y=0;y<128;y++)for(int x=0;x<128;x++)image.setRGB(x,y,random.nextInt());ByteArrayOutputStream out=new ByteArrayOutputStream();ImageIO.write(image,"png",out);return out.toByteArray();
    }
    class TestCard {
        final String studentId,cardId,label,issuanceId;final KeyPair issuer=CardClient.issuerKey();final Simulator sim=new Simulator(new SimulatorRuntime());final CardClient client=new CardClient(sim::transmitCommand);final byte[] temporary=CardClient.defaultPin(),pin=CardClient.temporaryPin();String token;
        TestCard()throws Exception {this(IntegrationSupport.this.student());}
        TestCard(String existingStudent)throws Exception {
            studentId=existingStudent;JsonNode issue=post("/admin/cards/issuances",adminToken,Map.of("studentId",studentId),200);issuanceId=issue.get("id").asText();cardId=issue.at("/card/id").asText();label=issue.at("/card/cardId").asText();
            while(Arrays.equals(temporary,pin)){byte[] fresh=CardClient.temporaryPin();System.arraycopy(fresh,0,pin,0,6);}
            byte[] parameters=CardClient.installation(issuer.getPublic());AID aid=new AID(CardClient.AID,(short)0,(byte)CardClient.AID.length);sim.installApplet(aid,EquipmentCard.class,parameters,(short)0,(byte)parameters.length);sim.selectApplet(aid);
            byte[] init=new byte[24];System.arraycopy(label.getBytes(StandardCharsets.US_ASCII),0,init,0,18);System.arraycopy(temporary,0,init,18,6);CardClient.requireSuccess(client.admin(1,init,issuer.getPrivate()));Arrays.fill(init,(byte)0);
            client.writeBlob(false,false,Base64.getDecoder().decode(issue.get("profileTlvBase64").asText()),issuer.getPrivate());client.writeBlob(true,false,PhotoTool.compress(ImageIO.read(new java.io.ByteArrayInputStream(photo()))),issuer.getPrivate());CardClient.requireSuccess(client.admin(2,new byte[0],issuer.getPrivate()));
            post("/admin/cards/issuances/"+issuanceId+"/complete",adminToken,Map.of("publicKey",Base64.getEncoder().encodeToString(client.cardPublicKey().getEncoded())),200);
        }
        void changePin()throws Exception {CardClient.requireSuccess(client.send(0x20,temporary));CardClient.requireSuccess(client.send(0x21,pin));CardClient.requireSuccess(client.send(0x20,pin));}
        String login()throws Exception {
            var c=post("/card/auth/challenge",null,Map.of("cardId",label),200);CardClient.requireSuccess(client.send(0x20,pin));var signed=client.send(0x51,Base64.getDecoder().decode(c.get("apduData").asText()));CardClient.requireSuccess(signed);
            token=post("/card/auth/verify",null,Map.of("challengeId",c.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(signed.getData())),200).get("token").asText();return token;
        }
        CardLoginController.Proof proof(JsonNode challenge)throws Exception {CardClient.requireSuccess(client.send(0x20,pin));var r=client.send(0x52,Base64.getDecoder().decode(challenge.get("apduData").asText()));CardClient.requireSuccess(r);return new CardLoginController.Proof(challenge.get("challengeId").asText(),Base64.getEncoder().encodeToString(r.getData()));}
    }
    TestCard card()throws Exception {TestCard c=new TestCard();c.changePin();c.login();return c;}
    String equipment()throws Exception {
        String suffix=UUID.randomUUID().toString().substring(0,12);String category=post("/admin/equipment-categories",adminToken,Map.of("name","CAT-"+suffix,"description","Development"),200).get("id").asText();
        return post("/admin/equipment",adminToken,Map.of("equipmentCode","EQ-"+suffix,"categoryId",category,"name","Laptop","description","Test device","serialNumber","SN-"+suffix,"replacementValue",5000000,"physicalCondition","GOOD"),200).get("id").asText();
    }
    JsonNode challenge(TestCard card,String purpose,String equipment,String target,Instant due)throws Exception {
        var i=new TransactionAuthorizer.Input(purpose,equipment,purpose.equals("BORROW_HANDOVER")?target:null,purpose.startsWith("RETURN")?target:null,"Lab work",clock.instant(),due);
        return post("/user/transactions/challenge",card.token,i,200);
    }
    JsonNode borrowRequest(TestCard card,String equipment,Instant due)throws Exception {return post("/user/borrow-requests",card.token,card.proof(challenge(card,"BORROW_REQUEST",equipment,null,due)),200);}
    Map<String,Object> inspection(){return Map.of("physicallyChecked",true,"note","Physical equipment and student identity checked");}
    /** Seed a valid legacy proof only for archive/read-model regression; no production endpoint creates these. */
    CardLoginController.Proof archivedProof(TestCard card,String purpose,String equipment,String target)throws Exception{
        String id=UUID.randomUUID().toString();byte[] nonce=new byte[32];new SecureRandom().nextBytes(nonce);
        var context=new TransactionAuthorizer.Context(id,purpose,card.studentId,card.cardId,actor(card.token).sessionId(),equipment,target,"Legacy archive",clock.instant(),clock.instant().plusSeconds(86400));
        String document=json.writeValueAsString(context);byte[] data=CardSignatures.transactionData(id,(byte)(purpose.startsWith("BORROW")?1:2),equipment,nonce);
        var proof=card.proof(json.valueToTree(Map.of("challengeId",id,"apduData",Base64.getEncoder().encodeToString(data))));
        jdbc.update("INSERT INTO auth_challenges(id,row_version,created_at,updated_at,card_id,session_id,challenge,purpose,transaction_context,payload_hash,status,expires_at,signature) VALUES (?,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),?,?,?,?,?,?,'VERIFIED',?,?)",id,card.cardId,context.sessionId(),nonce,purpose,document,AuthService.hash(document.getBytes(StandardCharsets.UTF_8)),java.sql.Timestamp.from(clock.instant().plusSeconds(120)),Base64.getDecoder().decode(proof.signature()));
        return proof;
    }
    Map<String,Object> returned(String condition){return Map.of("physicallyChecked",true,"condition",condition,"note","Physical return and equipment condition checked");}
    JsonNode handover(TestCard c,String equipment,Instant due)throws Exception {
        String request=borrowRequest(c,equipment,due).get("id").asText();post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);return post("/admin/borrow-requests/"+request+"/handover",adminToken,inspection(),200);
    }
}

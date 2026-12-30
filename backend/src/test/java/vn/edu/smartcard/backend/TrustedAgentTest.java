package vn.edu.smartcard.backend;

import org.junit.jupiter.api.Test;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.util.*;
import java.time.Duration;
import com.fasterxml.jackson.databind.JsonNode;
import static org.junit.jupiter.api.Assertions.*;

class TrustedAgentTest extends IntegrationSupport {
    record Device(String id,String device,KeyPair key){}
    Device register()throws Exception{
        var keygen=KeyPairGenerator.getInstance("EC");keygen.initialize(new ECGenParameterSpec("secp256r1"));KeyPair key=keygen.generateKeyPair();
        String device=UUID.randomUUID().toString();var p=post("/admin/card-agents/pairings",adminToken,Map.of(),200);
        var body=Map.of("code",p.path("code").asText(),"deviceId",device,"name","Integration device","publicKey",Base64.getEncoder().encodeToString(key.getPublic().getEncoded()));
        var result=post("/agent/register",null,body,200);post("/agent/register",null,body,401);
        return new Device(result.path("id").asText(),device,key);
    }
    Map<String,String> identity(Device d){return Map.of("agentId",d.id,"deviceId",d.device);}
    Map<String,String> proof(Device d,JsonNode c)throws Exception{
        Signature sig=Signature.getInstance("SHA256withECDSA");sig.initSign(d.key.getPrivate());sig.update(Base64.getDecoder().decode(c.path("payload").asText()));
        return Map.of("agentId",d.id,"deviceId",d.device,"nonce",c.path("nonce").asText(),"signature",Base64.getEncoder().encodeToString(sig.sign()));
    }
    String connect(Device d)throws Exception{return post("/agent/auth/verify",null,proof(d,post("/agent/auth/challenge",null,identity(d),200)),200).path("token").asText();}
    void heartbeat(String token)throws Exception{post("/agent/heartbeat",token,Map.of("readers",List.of(Map.of("name","reader","present",true))),200);}
    @Test void restartsUsePersistentPublicKeyAndNeverGainAdminPrivileges()throws Exception{
        Device d=register();String first=connect(d);heartbeat(first);get("/admin/students",first,401);
        String second=connect(d);assertNotEquals(first,second);post("/agent/heartbeat",first,Map.of("readers",List.of()),401);heartbeat(second);
        post("/auth/logout",adminToken,null,200);heartbeat(second);
        adminToken=loginAdmin();var rows=get("/admin/card-agents",adminToken,200);assertTrue(rows.toString().contains(d.device));
        var job=post("/admin/card-agents/"+d.id+"/jobs",adminToken,Map.of("operation","INSPECT","reader","reader","requestId",UUID.randomUUID()),200);
        assertEquals(job.path("id"),post("/agent/claim",second,Map.of(),200).path("id"));
    }
    @Test void replayWrongKeyExpiredChallengeAndUnknownDeviceAreRejected()throws Exception{
        Device d=register();var challenge=post("/agent/auth/challenge",null,identity(d),200);var proof=proof(d,challenge);
        post("/agent/auth/verify",null,proof,200);post("/agent/auth/verify",null,proof,401);
        var next=post("/agent/auth/challenge",null,identity(d),200);Device other=register();
        post("/agent/auth/verify",null,proof(new Device(d.id,d.device,other.key),next),401);
        clock.advance(Duration.ofSeconds(31));post("/agent/auth/verify",null,proof(d,next),401);
        post("/agent/auth/challenge",null,Map.of("agentId",UUID.randomUUID(),"deviceId",UUID.randomUUID()),401);
    }
    @Test void revokeStopsExistingTokenChallengeAndQueuedJobs()throws Exception{
        Device d=register();String token=connect(d);heartbeat(token);
        post("/admin/card-agents/"+d.id+"/jobs",adminToken,Map.of("operation","INSPECT","reader","reader","requestId",UUID.randomUUID()),200);
        post("/admin/card-agents/"+d.id+"/revoke",adminToken,Map.of(),200);
        post("/agent/claim",token,Map.of(),401);post("/agent/auth/challenge",null,identity(d),401);
        post("/admin/card-agents/"+d.id+"/jobs",adminToken,Map.of("operation","INSPECT","reader","reader","requestId",UUID.randomUUID()),409);
    }
    @Test void logoutRevokesJobAuthorityWithoutRevokingDeviceIdentity()throws Exception{
        Device d=register();String token=connect(d);heartbeat(token);
        post("/admin/card-agents/"+d.id+"/jobs",adminToken,Map.of("operation","INSPECT","reader","reader","requestId",UUID.randomUUID()),200);
        post("/auth/logout",adminToken,null,200);heartbeat(token);assertTrue(post("/agent/claim",token,Map.of(),200).isNull());
    }
    @Test void shortAccessExpiryCanRenewButCredentialExpiryRequiresRegistration()throws Exception{
        Device d=register();
        var grant=post("/agent/auth/verify",null,proof(d,post("/agent/auth/challenge",null,identity(d),200)),200);
        assertEquals(clock.instant().plusSeconds(600),java.time.Instant.parse(grant.path("expiresAt").asText()));
        String token=grant.path("token").asText();clock.advance(Duration.ofSeconds(301));heartbeat(token);
        clock.advance(Duration.ofSeconds(298));heartbeat(token);
        clock.advance(Duration.ofSeconds(1));
        assertEquals("AGENT_TOKEN_EXPIRED",post("/agent/heartbeat",token,Map.of("readers",List.of()),401).path("code").asText());
        heartbeat(connect(d));clock.advance(Duration.ofDays(91));
        assertEquals("DEVICE_CREDENTIAL_EXPIRED",post("/agent/auth/challenge",null,identity(d),401).path("code").asText());
    }
    @Test void mysqlTimestampPrecisionDoesNotChangeTheSignedChallenge()throws Exception{
        clock.now=NOW.plusNanos(123456789);
        Device d=register();heartbeat(connect(d));
    }
    @Test void pairingErrorsDistinguishExpiryReuseAndAdminLogout()throws Exception{
        var expired=post("/admin/card-agents/pairings",adminToken,Map.of(),200);clock.advance(Duration.ofSeconds(121));
        assertEquals("PAIRING_CODE_EXPIRED",post("/agent/pair",null,Map.of("code",expired.path("code").asText()),401).path("code").asText());
        assertEquals("PAIRING_CODE_INVALID",post("/agent/pair",null,Map.of("code","X".repeat(43)),401).path("code").asText());
        var p=post("/admin/card-agents/pairings",adminToken,Map.of(),200);post("/agent/pair",null,Map.of("code",p.path("code").asText()),200);
        assertEquals("PAIRING_CODE_ALREADY_USED",post("/agent/pair",null,Map.of("code",p.path("code").asText()),401).path("code").asText());
        var loggedOut=post("/admin/card-agents/pairings",adminToken,Map.of(),200);post("/auth/logout",adminToken,null,200);
        assertEquals("ADMIN_SESSION_EXPIRED",post("/agent/pair",null,Map.of("code",loggedOut.path("code").asText()),401).path("code").asText());
    }
    @Test void missingReaderPreventsNewJobsAndChallengeRequestsAreBounded()throws Exception{
        Device d=register();String token=connect(d);post("/agent/heartbeat",token,Map.of("readers",List.of()),200);
        post("/admin/card-agents/"+d.id+"/jobs",adminToken,Map.of("operation","ISSUE","reader","reader","requestId",UUID.randomUUID()),409);
        for(int i=0;i<11;i++)post("/agent/auth/challenge",null,identity(d),200);
        post("/agent/auth/challenge",null,identity(d),429);
    }
    @Test void issuanceRequiresFreshUnissuedInspectionAndClaimInvalidatesSnapshot()throws Exception{
        Device d=register();String token=connect(d);heartbeat(token);
        String path="/admin/card-agents/"+d.id+"/jobs";
        String issuance=post("/admin/cards/issuances",adminToken,Map.of("studentId",student()),200).path("id").asText();
        var issue=Map.of("operation","ISSUE","targetId",issuance,"reader","reader","requestId",UUID.randomUUID());
        assertEquals("CARD_NOT_READY",post(path,adminToken,issue,409).path("code").asText());
        inspect(path,token);clock.advance(Duration.ofSeconds(61));heartbeat(token);
        assertEquals("CARD_NOT_READY",post(path,adminToken,issue,409).path("code").asText());
        inspect(path,token);post(path,adminToken,issue,200);
        assertEquals("ISSUE",post("/agent/claim",token,Map.of(),200).path("operation").asText());
        var rows=get("/admin/card-agents",adminToken,200);
        for(var row:rows)if(row.path("id").asText().equals(d.id))assertFalse(row.path("readers").get(0).path("ready").asBoolean());
    }
    void inspect(String path,String token)throws Exception{
        String job=post(path,adminToken,Map.of("operation","INSPECT","reader","reader","requestId",UUID.randomUUID()),200).path("id").asText();
        var claim=post("/agent/claim",token,Map.of(),200);
        post("/agent/jobs/"+job+"/complete",token,Map.of("nonce",claim.path("nonce").asText(),"success",true,"chipStatus","00000000"),200);
    }
    @Test void racingRegistrationsConsumePairingCodeExactlyOnce()throws Exception{
        var p=post("/admin/card-agents/pairings",adminToken,Map.of(),200);
        var generator=KeyPairGenerator.getInstance("EC");generator.initialize(new ECGenParameterSpec("secp256r1"));
        String publicKey=Base64.getEncoder().encodeToString(generator.generateKeyPair().getPublic().getEncoded());
        var start=new java.util.concurrent.CountDownLatch(1);var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try{
            java.util.concurrent.Callable<Integer> attempt=()->{start.await();return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/agent/register").contentType("application/json").content(json.writeValueAsBytes(Map.of("code",p.path("code").asText(),"deviceId",UUID.randomUUID(),"name","Concurrent TEST","publicKey",publicKey)))).andReturn().getResponse().getStatus();};
            var first=pool.submit(attempt);var second=pool.submit(attempt);start.countDown();
            var statuses=new ArrayList<>(List.of(first.get(15,java.util.concurrent.TimeUnit.SECONDS),second.get(15,java.util.concurrent.TimeUnit.SECONDS)));Collections.sort(statuses);assertEquals(List.of(200,401),statuses);
        }finally{pool.shutdownNow();}
    }
}

package vn.edu.smartcard.backend;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class CardAgentSecurityTest extends IntegrationSupport {
    String[] paired()throws Exception{var p=post("/admin/card-agents/pairings",adminToken,Map.of(),200);var r=post("/agent/pair",null,Map.of("code",p.get("code").asText()),200);return new String[]{r.get("id").asText(),r.get("token").asText()};}
    @Test void pairingIsSingleUseAndAgentCannotActAsAdministrator() throws Exception {
        var pairing=post("/admin/card-agents/pairings",adminToken,Map.of(),200);
        String code=pairing.get("code").asText();
        var paired=post("/agent/pair",null,Map.of("code",code),200);
        String token=paired.get("token").asText();
        post("/agent/pair",null,Map.of("code",code),401);
        get("/admin/students",token,401);
        post("/agent/heartbeat",token,Map.of("readers",java.util.List.of()),200);
        post("/auth/logout",adminToken,null,200);
        post("/agent/heartbeat",token,Map.of("readers",java.util.List.of()),401);
    }
    @Test void expiredPairingAndExpiredAgentTokensAreRejected()throws Exception{
        var p=post("/admin/card-agents/pairings",adminToken,Map.of(),200);clock.advance(java.time.Duration.ofSeconds(121));post("/agent/pair",null,Map.of("code",p.get("code").asText()),401);
        String[] a=paired();clock.advance(java.time.Duration.ofMinutes(31));post("/agent/heartbeat",a[1],Map.of("readers",java.util.List.of()),401);
    }
    @Test void jobsAreScopedSingleClaimAndCompletionIsIdempotent()throws Exception{
        String[] a=paired(),b=paired();String path="/admin/card-agents/"+a[0]+"/jobs";var input=Map.of("operation","INSPECT","reader","test reader","requestId",java.util.UUID.randomUUID().toString());
        var job=post(path,adminToken,input,200);assertEquals(job.get("id"),post(path,adminToken,input,200).get("id"));
        post(path,adminToken,Map.of("operation","INSPECT","reader","test reader","requestId",java.util.UUID.randomUUID().toString()),409);
        var claim=post("/agent/claim",a[1],Map.of(),200);assertTrue(post("/agent/claim",a[1],Map.of(),200).isNull());String complete="/agent/jobs/"+job.get("id").asText()+"/complete";
        var result=Map.of("nonce",claim.get("nonce").asText(),"success",true,"chipStatus","00000000","profileVersion",0);
        post(complete,b[1],result,403);post(complete,a[1],Map.of("nonce","wrong-nonce","success",true),403);
        assertEquals("SUCCEEDED",post(complete,a[1],result,200).get("status").asText());post(complete,a[1],result,200);
        post(complete,a[1],Map.of("nonce",claim.get("nonce").asText(),"success",true,"chipStatus","02010300"),409);
    }
    @Test void agentCannotCreateJobsOrUseArbitraryOperations()throws Exception{
        String[] a=paired();post("/admin/card-agents/"+a[0]+"/jobs",a[1],Map.of("operation","INSPECT","reader","x","requestId",java.util.UUID.randomUUID().toString()),401);
        post("/admin/card-agents/"+a[0]+"/jobs",adminToken,Map.of("operation","RAW_APDU","reader","x","requestId",java.util.UUID.randomUUID().toString()),400);
        post("/agent/heartbeat",null,Map.of("readers",java.util.List.of()),401);
        post("/agent/heartbeat","invalid",Map.of("readers",java.util.List.of()),401);
    }
    @Test void wrongAdminSessionCannotReadOrEnqueueWorkForAnotherWorkstation()throws Exception{
        String[] a=paired();String other=loginAdmin();get("/admin/card-agents",other,200);post("/admin/card-agents/"+a[0]+"/jobs",other,Map.of("operation","INSPECT","reader","test","requestId",java.util.UUID.randomUUID().toString()),403);
    }
    @Test void operationCannotCompleteAfterItsDeadline()throws Exception{
        String[] a=paired();var job=post("/admin/card-agents/"+a[0]+"/jobs",adminToken,Map.of("operation","INSPECT","reader","test","requestId",java.util.UUID.randomUUID().toString()),200);var claim=post("/agent/claim",a[1],Map.of(),200);clock.advance(java.time.Duration.ofSeconds(301));
        post("/agent/jobs/"+job.get("id").asText()+"/complete",a[1],Map.of("nonce",claim.get("nonce").asText(),"success",true),409);assertEquals("EXPIRED",get("/admin/card-agents/jobs/"+job.get("id").asText(),adminToken,200).get("status").asText());
    }
    @Test void finalizedChipCanBeReconciledOnlyAgainstPreviouslyRecordedFingerprint()throws Exception{
        String studentId=student();String issuance=post("/admin/cards/issuances",adminToken,Map.of("studentId",studentId),200).get("id").asText();String label=get("/admin/cards/issuances/"+issuance,adminToken,200).get("card").get("cardId").asText();String[] agent=paired();String path="/admin/card-agents/"+agent[0]+"/jobs";
        var original=post(path,adminToken,Map.of("operation","ISSUE","targetId",issuance,"reader","test","requestId",java.util.UUID.randomUUID().toString()),200);var claim=post("/agent/claim",agent[1],Map.of(),200);
        var generator=java.security.KeyPairGenerator.getInstance("RSA");generator.initialize(2048);String key=java.util.Base64.getEncoder().encodeToString(generator.generateKeyPair().getPublic().getEncoded());
        post("/agent/jobs/"+original.get("id").asText()+"/progress",agent[1],Map.of("nonce",claim.get("nonce").asText(),"stage","INITIALIZED","cardLabel",label,"publicKey",key),200);
        clock.advance(java.time.Duration.ofSeconds(301));
        post(path,adminToken,Map.of("operation","ISSUE","targetId",issuance,"reader","test","requestId",java.util.UUID.randomUUID().toString()),409);
        assertEquals(1,get("/admin/card-agents/issuances/"+issuance+"/jobs",adminToken,200).size());
        var reconcile=post(path,adminToken,Map.of("operation","RECONCILE_ISSUANCE","targetId",issuance,"reader","test","requestId",java.util.UUID.randomUUID().toString()),200);var next=post("/agent/claim",agent[1],Map.of(),200);assertTrue(next.hasNonNull("expectedFingerprint"));
        var result=Map.of("nonce",next.get("nonce").asText(),"success",true,"cardLabel",label,"publicKey",key,"chipStatus","02010300","profileVersion",2);post("/agent/jobs/"+reconcile.get("id").asText()+"/complete",agent[1],result,200);
        assertEquals("ISSUED_PENDING_VERIFICATION",get("/admin/cards/issuances/"+issuance,adminToken,200).get("card").get("status").asText());
    }
}

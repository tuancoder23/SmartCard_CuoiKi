package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.*;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
class AuthenticationSecurityTest extends IntegrationSupport {
    @Test void adminLoginRejectsWrongPasswordAndEnforcesRateLimit()throws Exception {
        for(int i=0;i<5;i++)post("/admin/auth/login",null,Map.of("username",ADMIN,"password","incorrect-value"),401);
        post("/admin/auth/login",null,Map.of("username",ADMIN,"password",PASSWORD),429);clock.advance(Duration.ofMinutes(6));loginAdmin();
    }
    @Test void adminAndUserRoutesRejectTheOtherRoleAndAnonymous()throws Exception {
        TestCard c=card();get("/admin/students",c.token,403);get("/user/profile",adminToken,403);get("/admin/students",null,401);
    }
    @Test void opaqueTokensAreHashedAndLogoutRevokesImmediately()throws Exception {
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM auth_sessions WHERE token_hash=?",Integer.class,adminToken));assertEquals(64,jdbc.queryForObject("SELECT LENGTH(token_hash) FROM auth_sessions WHERE token_hash=?",Integer.class,AuthHash.hash(adminToken)));
        post("/auth/logout",adminToken,null,200);get("/auth/me",adminToken,401);
    }
    @Test void wrongCardSignatureDoesNotConsumeThenCorrectSignatureWorksOnce()throws Exception {
        TestCard c=card();var ch=post("/card/auth/challenge",null,Map.of("cardId",c.label),200);
        post("/card/auth/verify",null,Map.of("challengeId",ch.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(new byte[256])),401);
        c.client.send(0x20,c.pin);byte[] signature=c.client.send(0x51,Base64.getDecoder().decode(ch.get("apduData").asText())).getData();var proof=Map.of("challengeId",ch.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(signature));post("/card/auth/verify",null,proof,200);post("/card/auth/verify",null,proof,409);
    }
    @Test void expiredChallengeIsRejectedEvenWithRealSignature()throws Exception {
        TestCard c=card();var ch=post("/card/auth/challenge",null,Map.of("cardId",c.label),200);c.client.send(0x20,c.pin);byte[] sig=c.client.send(0x51,Base64.getDecoder().decode(ch.get("apduData").asText())).getData();clock.advance(Duration.ofMinutes(3));post("/card/auth/verify",null,Map.of("challengeId",ch.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(sig)),409);
    }
    @ParameterizedTest @ValueSource(strings={"lock","revoke"}) void remoteCardLockOrRevokeRevokesExistingSessions(String operation)throws Exception {
        TestCard c=card();post("/admin/cards/"+c.cardId+"/"+operation,adminToken,Map.of("reason","Administrative test"),200);get("/user/profile",c.token,401);post("/card/auth/challenge",null,Map.of("cardId",c.label),409);
    }
    @Test void revocationIsTerminalAndUnlockCannotActivateBeforePossessionProof()throws Exception {
        TestCard c=new TestCard();post("/admin/cards/"+c.cardId+"/lock",adminToken,Map.of("reason","Temporary hold"),200);var r=post("/admin/cards/"+c.cardId+"/unlock",adminToken,null,200);assertEquals("ISSUED_PENDING_VERIFICATION",r.get("status").asText());
        post("/admin/cards/"+c.cardId+"/revoke",adminToken,Map.of("reason","Replacement"),200);post("/admin/cards/"+c.cardId+"/unlock",adminToken,null,409);
    }
    @Test void expiredSessionAndExpiredCardAreRejected()throws Exception {
        TestCard c=card();clock.advance(Duration.ofMinutes(61));get("/user/profile",c.token,401);adminToken=loginAdmin();c.login();jdbc.update("UPDATE smart_cards SET expired_at=? WHERE id=?",java.sql.Timestamp.from(clock.instant().minusSeconds(1)),c.cardId);get("/user/profile",c.token,401);post("/card/auth/challenge",null,Map.of("cardId",c.label),409);
    }
    @Test void otherStudentDataIsNotReachableThroughOwnProfileOrObjectIds()throws Exception {
        TestCard first=card();TestCard second=card();assertEquals(first.studentId,get("/user/profile",first.token,200).get("id").asText());String req=borrowRequest(second,equipment(),clock.instant().plusSeconds(3600)).get("id").asText();get("/user/borrow-requests/"+req,first.token,403);
    }
    @Test void injectedRoleAndStudentIdFieldsAreRejected()throws Exception {
        TestCard c=card();post("/card/auth/verify",null,Map.of("challengeId",UUID.randomUUID().toString(),"signature","AA==","role","ADMIN","studentId",c.studentId),400);
    }
    private static class AuthHash {static String hash(String value){return vn.edu.smartcard.backend.auth.AuthService.hash(value.getBytes(java.nio.charset.StandardCharsets.US_ASCII));}}
}

package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.time.*;
import vn.edu.smartcard.backend.auth.*;
import static org.junit.jupiter.api.Assertions.*;
class TransactionSecurityTest extends IntegrationSupport {
    @Test void sameProofRetryReturnsSameRequestWithoutSecondBusinessEffect()throws Exception {
        TestCard c=card();String eq=equipment();var proof=c.proof(challenge(c,"BORROW_REQUEST",eq,null,clock.instant().plusSeconds(3600)));var first=post("/user/borrow-requests",c.token,proof,200);var second=post("/user/borrow-requests",c.token,proof,200);assertEquals(first.get("id"),second.get("id"));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_requests WHERE authorization_challenge_id=?",Integer.class,proof.challengeId()));
    }
    @Test void signedBorrowCannotChangeEquipmentOrDueDateAtSubmission()throws Exception {
        TestCard c=card();String eq=equipment();Instant due=clock.instant().plusSeconds(3600);var proof=c.proof(challenge(c,"BORROW_REQUEST",eq,null,due));
        post("/user/borrow-requests",c.token,Map.of("challengeId",proof.challengeId(),"signature",proof.signature(),"equipmentId",equipment(),"expectedReturnAt",due.plusSeconds(1000)),400);
        var created=post("/user/borrow-requests",c.token,proof,200);assertEquals(eq,created.get("equipmentId").asText());assertEquals(due,Instant.parse(created.get("expectedReturnAt").asText()));
    }
    @Test void challengeIsBoundToStudentSessionAndPurpose()throws Exception {
        TestCard one=card();TestCard two=card();var proof=one.proof(challenge(one,"BORROW_REQUEST",equipment(),null,clock.instant().plusSeconds(3600)));
        post("/user/borrow-requests",two.token,proof,403);post("/user/return-requests",one.token,proof,409);one.login();post("/user/borrow-requests",one.token,proof,409);
    }
    @Test void loginChallengeCannotAuthorizeBorrow()throws Exception {
        TestCard c=card();var ch=post("/card/auth/challenge",null,Map.of("cardId",c.label),200);c.client.send(0x20,c.pin);var sig=c.client.send(0x51,Base64.getDecoder().decode(ch.get("apduData").asText()));post("/user/borrow-requests",c.token,Map.of("challengeId",ch.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(sig.getData())),409);
    }
    @Test void freshPinIsRequiredByActualAppletAfterLoginAndEachSignature()throws Exception {
        TestCard c=card();var ch=challenge(c,"BORROW_REQUEST",equipment(),null,clock.instant().plusSeconds(3600));byte[] bytes=Base64.getDecoder().decode(ch.get("apduData").asText());assertEquals(0x6982,c.client.send(0x52,bytes).getSW());c.proof(ch);assertEquals(0x6982,c.client.send(0x52,bytes).getSW());
    }
    @Test void actualSignatureOnChangedTransactionPayloadIsRejected()throws Exception {
        TestCard c=card();var ch=challenge(c,"BORROW_REQUEST",equipment(),null,clock.instant().plusSeconds(3600));byte[] payload=Base64.getDecoder().decode(ch.get("apduData").asText());payload[20]^=1;c.client.send(0x20,c.pin);byte[] sig=c.client.send(0x52,payload).getData();post("/user/borrow-requests",c.token,Map.of("challengeId",ch.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(sig)),401);
    }
    @Test void expiredTransactionAndRevokedSessionCannotCommit()throws Exception {
        TestCard c=card();var p=c.proof(challenge(c,"BORROW_REQUEST",equipment(),null,clock.instant().plusSeconds(3600)));clock.advance(Duration.ofMinutes(3));post("/user/borrow-requests",c.token,p,409);post("/auth/logout",c.token,null,200);post("/user/borrow-requests",c.token,p,401);
    }
    @Test void wrongCardKeyCannotProvePossessionOfAnotherCard()throws Exception {
        TestCard first=card();TestCard second=card();var ch=post("/card/auth/challenge",null,Map.of("cardId",second.label),200);first.client.send(0x20,first.pin);byte[] signature=first.client.send(0x51,Base64.getDecoder().decode(ch.get("apduData").asText())).getData();post("/card/auth/verify",null,Map.of("challengeId",ch.get("challengeId").asText(),"signature",Base64.getEncoder().encodeToString(signature)),401);
    }
    @Test void handoverRequiresVerifiedProofAndCardRevocationCancelsPreparedProof()throws Exception {
        TestCard c=card();String req=borrowRequest(c,equipment(),clock.instant().plusSeconds(3600)).get("id").asText();post("/admin/borrow-requests/"+req+"/approve",adminToken,null,200);var ch=challenge(c,"BORROW_HANDOVER",null,req,null);
        post("/admin/borrow-requests/"+req+"/handover",adminToken,Map.of("challengeId",ch.get("challengeId").asText()),409);
        var proof=c.proof(ch);post("/user/transactions/"+proof.challengeId()+"/authorize",c.token,proof,200);post("/admin/cards/"+c.cardId+"/lock",adminToken,Map.of("reason","Card suspended"),200);post("/admin/borrow-requests/"+req+"/handover",adminToken,Map.of("challengeId",proof.challengeId()),409);assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_records WHERE request_id=?",Integer.class,req));
    }
    @Test void replacementCardKeepsStudentAndBorrowHistory()throws Exception {
        TestCard old=card();handover(old,equipment(),clock.instant().plusSeconds(3600));post("/admin/cards/"+old.cardId+"/revoke",adminToken,Map.of("reason","Lost original card"),200);
        TestCard replacement=new TestCard(old.studentId);replacement.changePin();replacement.login();assertNotEquals(old.label,replacement.label);assertFalse(Arrays.equals(old.client.cardPublicKey().getEncoded(),replacement.client.cardPublicKey().getEncoded()));assertEquals(1,get("/user/history",replacement.token,200).get("total").asInt());
    }
}

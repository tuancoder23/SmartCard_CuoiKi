package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.time.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
class SmartCardEndToEndTest extends IntegrationSupport {
    @Test void actualAppletCompletesLoginBorrowHandoverReturnAndHistory()throws Exception {
        TestCard c=card();assertEquals("USER",get("/auth/me",c.token,200).get("principalType").asText());
        String eq=equipment();JsonNodeHolder holder=new JsonNodeHolder(handover(c,eq,clock.instant().plus(Duration.ofDays(2))).get("id").asText());
        assertEquals("BORROWED",get("/user/equipment/"+eq,c.token,200).get("status").asText());
        var returnProof=c.proof(challenge(c,"RETURN_REQUEST",null,holder.id,null));String rr=post("/user/return-requests",c.token,returnProof,200).get("id").asText();
        assertNull(jdbc.queryForObject("SELECT returned_at FROM borrow_records WHERE id=?",java.sql.Timestamp.class,holder.id));
        var confirmation=c.proof(challenge(c,"RETURN_CONFIRMATION",null,holder.id,null));post("/user/transactions/"+confirmation.challengeId()+"/authorize",c.token,confirmation,200);
        post("/admin/return-requests/"+rr+"/confirm",adminToken,Map.of("challengeId",confirmation.challengeId(),"condition","GOOD","note","Physical receipt verified"),200);
        assertEquals("AVAILABLE",get("/user/equipment/"+eq,c.token,200).get("status").asText());assertEquals(1,get("/user/history",c.token,200).get("total").asInt());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_records WHERE request_id=(SELECT request_id FROM borrow_records WHERE id=?)",Integer.class,holder.id));
    }
    private record JsonNodeHolder(String id){}
    @Test void firstProofActivatesPendingCardOnlyAfterAppletPinChange()throws Exception {
        TestCard c=new TestCard();assertEquals("ISSUED_PENDING_VERIFICATION",jdbc.queryForObject("SELECT status FROM smart_cards WHERE id=?",String.class,c.cardId));
        c.client.send(0x20,c.temporary);assertEquals(0x6982,c.client.send(0x51,new byte[32]).getSW());c.changePin();c.login();assertEquals("ACTIVE",jdbc.queryForObject("SELECT status FROM smart_cards WHERE id=?",String.class,c.cardId));
    }
    @Test void overdueAndDamageAreChargedOnceAtPhysicalReceiptAndCanBeSettled()throws Exception {
        TestCard c=card();String eq=equipment();String borrow=handover(c,eq,clock.instant().plusSeconds(3600)).get("id").asText();
        var p=c.proof(challenge(c,"RETURN_REQUEST",null,borrow,null));String rr=post("/user/return-requests",c.token,p,200).get("id").asText();clock.advance(Duration.ofHours(26));adminToken=loginAdmin();c.login();
        var confirm=c.proof(challenge(c,"RETURN_CONFIRMATION",null,borrow,null));post("/user/transactions/"+confirm.challengeId()+"/authorize",c.token,confirm,200);
        var input=Map.of("challengeId",confirm.challengeId(),"condition","DAMAGED","repairFee",150000,"note","Screen inspection");post("/admin/return-requests/"+rr+"/confirm",adminToken,input,200);post("/admin/return-requests/"+rr+"/confirm",adminToken,input,409);
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM violations WHERE borrow_id=?",Integer.class,borrow));
        assertEquals(new BigDecimal("20000.00"),jdbc.queryForObject("SELECT compensation_fee FROM violations WHERE borrow_id=? AND violation_type='OVERDUE'",BigDecimal.class,borrow));
        assertFalse(get("/user/borrow-eligibility",c.token,200).get("eligible").asBoolean());
        var rows=get("/user/violations",c.token,200).get("items");for(var v:rows)post("/admin/violations/"+v.get("id").asText()+"/settle",adminToken,null,200);
        assertTrue(get("/user/borrow-eligibility",c.token,200).get("eligible").asBoolean());assertEquals("MAINTENANCE",get("/user/equipment/"+eq,c.token,200).get("status").asText());
    }
}

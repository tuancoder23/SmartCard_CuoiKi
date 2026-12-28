package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.smartcard.backend.config.WorkflowMaintenance;
import java.util.*;
import java.time.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
class BorrowReturnRulesTest extends IntegrationSupport {
    @Autowired WorkflowMaintenance maintenance;
    @Test void approvalDoesNotCreateRecordAndHandoverBeforeApprovalFails()throws Exception {
        TestCard c=card();String eq=equipment();String request=borrowRequest(c,eq,clock.instant().plusSeconds(3600)).get("id").asText();post("/admin/borrow-requests/"+request+"/handover",adminToken,Map.of("challengeId",UUID.randomUUID().toString()),409);post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_records WHERE request_id=?",Integer.class,request));
    }
    @Test void maximumBorrowLimitAndOverdueAreRechecked()throws Exception {
        TestCard c=card();for(int i=0;i<3;i++)handover(c,equipment(),clock.instant().plusSeconds(3600));var result=get("/user/borrow-eligibility",c.token,200);assertFalse(result.get("eligible").asBoolean());assertTrue(result.get("reasons").toString().contains("BORROW_LIMIT_EXCEEDED"));
        post("/user/transactions/challenge",c.token,new vn.edu.smartcard.backend.auth.TransactionAuthorizer.Input("BORROW_REQUEST",equipment(),null,null,"Fourth",clock.instant(),clock.instant().plusSeconds(3600)),409);
        clock.advance(Duration.ofMinutes(61));c.login();assertTrue(get("/user/borrow-eligibility",c.token,200).get("reasons").toString().contains("OVERDUE_EQUIPMENT"));
    }
    @Test void reservationExpirationReleasesEquipmentWithoutBorrowRecord()throws Exception {
        TestCard c=card();String eq=equipment();String request=borrowRequest(c,eq,clock.instant().plus(Duration.ofDays(2))).get("id").asText();post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);clock.advance(Duration.ofMinutes(61));maintenance.expire();assertEquals("EXPIRED",jdbc.queryForObject("SELECT status FROM borrow_requests WHERE id=?",String.class,request));assertEquals("AVAILABLE",jdbc.queryForObject("SELECT status FROM equipment WHERE id=?",String.class,eq));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_records WHERE request_id=?",Integer.class,request));
    }
    @Test void rejectsUnavailableEquipmentAndInvalidBorrowPeriod()throws Exception {
        TestCard c=card();String eq=equipment();post("/admin/equipment/"+eq+"/status",adminToken,Map.of("status","MAINTENANCE"),200);post("/user/transactions/challenge",c.token,new vn.edu.smartcard.backend.auth.TransactionAuthorizer.Input("BORROW_REQUEST",eq,null,null,"Unavailable",clock.instant(),clock.instant().plusSeconds(3600)),409);
        post("/admin/equipment/"+eq+"/status",adminToken,Map.of("status","AVAILABLE"),200);post("/user/transactions/challenge",c.token,new vn.edu.smartcard.backend.auth.TransactionAuthorizer.Input("BORROW_REQUEST",eq,null,null,"Too long",clock.instant(),clock.instant().plus(Duration.ofDays(8))),409);
    }
    @Test void returnRequestTimeDoesNotEndOverdueTrackingAndViolationsDoNotPreventReturn()throws Exception {
        TestCard c=card();String eq=equipment();String borrow=handover(c,eq,clock.instant().plusSeconds(3600)).get("id").asText();clock.advance(Duration.ofMinutes(61));c.login();var proof=c.proof(challenge(c,"RETURN_REQUEST",null,borrow,null));post("/user/return-requests",c.token,proof,200);assertNull(jdbc.queryForObject("SELECT returned_at FROM borrow_records WHERE id=?",java.sql.Timestamp.class,borrow));assertTrue(get("/user/borrow-eligibility",c.token,200).get("reasons").toString().contains("OVERDUE_EQUIPMENT"));
    }
    @Test void lostCardUsesExplicitAuditedExceptionalReturnWithoutSignature()throws Exception {
        TestCard c=card();String eq=equipment();String borrow=handover(c,eq,clock.instant().plusSeconds(3600)).get("id").asText();post("/admin/cards/"+c.cardId+"/lock",adminToken,Map.of("reason","Card lost"),200);
        var result=post("/admin/borrow-records/"+borrow+"/exceptional-return",adminToken,Map.of("condition","GOOD","exceptionReason","Identity verified with university student registry","note","Physical return"),200);
        assertTrue(result.get("exceptional").asBoolean());assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action='EXCEPTIONAL_RETURN_WITHOUT_CARD_PROOF' AND entity_id=?",Integer.class,result.get("id").asText()));assertNull(jdbc.queryForObject("SELECT confirmation_authorization_id FROM return_requests WHERE id=?",String.class,result.get("id").asText()));
    }
    @Test void lossCompensationUsesReplacementValueAndDoesNotAlsoCreateDamageCharge()throws Exception {
        TestCard c=card();String eq=equipment();String borrow=handover(c,eq,clock.instant().plusSeconds(3600)).get("id").asText();var req=c.proof(challenge(c,"RETURN_REQUEST",null,borrow,null));String rr=post("/user/return-requests",c.token,req,200).get("id").asText();var confirm=c.proof(challenge(c,"RETURN_CONFIRMATION",null,borrow,null));post("/user/transactions/"+confirm.challengeId()+"/authorize",c.token,confirm,200);post("/admin/return-requests/"+rr+"/confirm",adminToken,Map.of("challengeId",confirm.challengeId(),"condition","LOST"),200);
        assertEquals(new BigDecimal("5000000.00"),jdbc.queryForObject("SELECT compensation_fee FROM violations WHERE borrow_id=? AND violation_type='LOST'",BigDecimal.class,borrow));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM violations WHERE borrow_id=? AND violation_type='DAMAGED'",Integer.class,borrow));
    }
    @Test void cancellingReservationReleasesEquipmentAndRejectReasonIsRecorded()throws Exception {
        TestCard c=card();String eq=equipment();String request=borrowRequest(c,eq,clock.instant().plusSeconds(3600)).get("id").asText();post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);post("/user/borrow-requests/"+request+"/cancel",c.token,null,200);assertEquals("AVAILABLE",get("/user/equipment/"+eq,c.token,200).get("status").asText());String next=borrowRequest(c,eq,clock.instant().plusSeconds(3600)).get("id").asText();var rejected=post("/admin/borrow-requests/"+next+"/reject",adminToken,Map.of("reason","Reserved for maintenance"),200);assertEquals("REJECTED",rejected.get("status").asText());
    }
    @Test void historicalFeesDoNotChangeWhenPoliciesChange()throws Exception {
        TestCard c=card();String borrow=handover(c,equipment(),clock.instant().plusSeconds(60)).get("id").asText();clock.advance(Duration.ofMinutes(2));var request=c.proof(challenge(c,"RETURN_REQUEST",null,borrow,null));String rr=post("/user/return-requests",c.token,request,200).get("id").asText();var proof=c.proof(challenge(c,"RETURN_CONFIRMATION",null,borrow,null));post("/user/transactions/"+proof.challengeId()+"/authorize",c.token,proof,200);post("/admin/return-requests/"+rr+"/confirm",adminToken,Map.of("challengeId",proof.challengeId(),"condition","GOOD"),200);
        BigDecimal fee=jdbc.queryForObject("SELECT compensation_fee FROM violations WHERE borrow_id=?",BigDecimal.class,borrow);String original=jdbc.queryForObject("SELECT setting_value FROM system_settings WHERE setting_key='overdue_daily_fee'",String.class);
        try {exchange("PUT","/admin/settings/overdue_daily_fee",adminToken,Map.of("value","20000.00"),200);assertEquals(fee,jdbc.queryForObject("SELECT compensation_fee FROM violations WHERE borrow_id=?",BigDecimal.class,borrow));} finally {jdbc.update("UPDATE system_settings SET setting_value=? WHERE setting_key='overdue_daily_fee'",original);}
    }
    @Test void openIssuanceExpiresAndDoesNotBecomeActiveAutomatically()throws Exception {
        var issue=post("/admin/cards/issuances",adminToken,Map.of("studentId",student()),200);clock.advance(Duration.ofMinutes(31));maintenance.expire();assertEquals("ISSUE_FAILED",jdbc.queryForObject("SELECT status FROM smart_cards WHERE id=?",String.class,issue.at("/card/id").asText()));
    }
    @Test void futurePlannedBorrowDateCannotBypassMaximumDurationAtActualHandover()throws Exception {
        TestCard c=card();String eq=equipment();var input=new vn.edu.smartcard.backend.auth.TransactionAuthorizer.Input("BORROW_REQUEST",eq,null,null,"Future booking",clock.instant().plus(Duration.ofDays(10)),clock.instant().plus(Duration.ofDays(11)));
        var ch=post("/user/transactions/challenge",c.token,input,200);String request=post("/user/borrow-requests",c.token,c.proof(ch),200).get("id").asText();post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);var proof=c.proof(challenge(c,"BORROW_HANDOVER",null,request,null));post("/user/transactions/"+proof.challengeId()+"/authorize",c.token,proof,200);post("/admin/borrow-requests/"+request+"/handover",adminToken,Map.of("challengeId",proof.challengeId()),409);assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_records WHERE request_id=?",Integer.class,request));
    }
}

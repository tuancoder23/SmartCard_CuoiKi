package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class Phase3ReadModelsTest extends IntegrationSupport {
    @Test void targetProofIsNotHiddenByHundredNewerProofsForOtherTargets()throws Exception{
        TestCard card=card();String eq=equipment();String request=borrowRequest(card,eq,clock.instant().plusSeconds(86400)).get("id").asText();
        post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);
        var proof=card.proof(challenge(card,"BORROW_HANDOVER",null,request,null));
        post("/user/transactions/"+proof.challengeId()+"/authorize",card.token,proof,200);
        // Read-model volume fixture only. The proof of the target uses the real Applet.
        for(int i=0;i<101;i++)jdbc.update("INSERT INTO auth_challenges(id,row_version,created_at,updated_at,card_id,session_id,challenge,purpose,transaction_context,payload_hash,status,expires_at) SELECT ?,0,TIMESTAMPADD(SECOND,1,created_at),updated_at,card_id,session_id,challenge,purpose,JSON_SET(transaction_context,'$.targetId',?),payload_hash,status,expires_at FROM auth_challenges WHERE id=?",UUID.randomUUID().toString(),UUID.randomUUID().toString(),proof.challengeId());
        var listed=get("/admin/transaction-proofs?purpose=BORROW_HANDOVER&targetId="+request,adminToken,200);
        assertEquals(1,listed.size());assertEquals(proof.challengeId(),listed.get(0).get("id").asText());
    }
    @Test void borrowDetailsAndReturnEstimatesUseCurrentBackendPoliciesAndHistoryFiltersOverdue()throws Exception{
        TestCard card=card();String eq=equipment();var due=clock.instant().plusSeconds(86400);var request=borrowRequest(card,eq,due);String id=request.get("id").asText();
        var detail=get("/admin/views/borrow-requests/"+id,adminToken,200);assertEquals(card.label,detail.get("card").get("cardId").asText());assertTrue(detail.get("eligibility").get("eligible").asBoolean());assertEquals(0,detail.get("unpaidViolations").get("total").asInt());
        post("/admin/borrow-requests/"+id+"/approve",adminToken,null,200);var proof=card.proof(challenge(card,"BORROW_HANDOVER",null,id,null));post("/user/transactions/"+proof.challengeId()+"/authorize",card.token,proof,200);String borrow=post("/admin/borrow-requests/"+id+"/handover",adminToken,Map.of("challengeId",proof.challengeId()),200).get("id").asText();
        assertEquals(0,get("/admin/views/borrow-records?overdue=true&equipmentId="+eq,adminToken,200).get("total").asInt());
        var returnProof=card.proof(challenge(card,"RETURN_REQUEST",null,borrow,null));post("/user/return-requests",card.token,returnProof,200);
        clock.advance(java.time.Duration.ofHours(25));adminToken=loginAdmin();assertEquals(1,get("/admin/views/borrow-records?overdue=true&equipmentId="+eq,adminToken,200).get("total").asInt());
        var returned=get("/admin/views/return-requests?equipmentId="+eq,adminToken,200).get("items").get(0);assertEquals(1,returned.get("overdueDays").asInt());assertEquals(new java.math.BigDecimal("10000.00"),returned.get("overdueFeeEstimate").decimalValue().setScale(2));
        assertNull(jdbc.queryForObject("SELECT returned_at FROM borrow_records WHERE id=?",java.sql.Timestamp.class,borrow));
    }
    @Test void studentFiltersAndPaginationUseFullServerDataset()throws Exception{
        String id=student();var row=get("/admin/students/"+id,adminToken,200);String code=row.get("studentCode").asText();
        var found=get("/admin/views/students?search="+code+"&status=ACTIVE&page=0&size=1",adminToken,200);
        assertEquals(1,found.get("total").asInt());assertEquals(id,found.get("items").get(0).get("student").get("id").asText());
        assertEquals(0,get("/admin/views/students?search="+code+"&status=BLOCKED",adminToken,200).get("total").asInt());
        assertEquals(0,get("/admin/views/students?search="+code+"&page=1&size=1",adminToken,200).get("items").size());
        assertFalse(found.toString().contains("photo\":"));assertFalse(found.toString().contains("pin"));
    }
    @Test void allAdministrationReadModelsRequireSessionAndHavePageContracts()throws Exception{
        for(String resource:List.of("students","cards","categories","equipment","borrow-requests","borrow-records","return-requests","violations","audit-logs")){
            get("/admin/views/"+resource,null,401);var page=get("/admin/views/"+resource+"?size=2",adminToken,200);assertTrue(page.has("items"));assertTrue(page.get("items").size()<=2);assertTrue(page.has("total"));
        }
    }
    @Test void dashboardUsesDatabaseCountsAndProofListingHasNoSignatures()throws Exception{
        var overview=get("/admin/overview",adminToken,200);assertEquals(jdbc.queryForObject("SELECT COUNT(*) FROM smart_cards",Long.class),overview.get("cards").asLong());
        assertTrue(overview.get("workflow").has("unpaidCompensation"));
        get("/admin/transaction-proofs?purpose=LOGIN&targetId="+UUID.randomUUID(),adminToken,409);
        assertEquals(0,get("/admin/transaction-proofs?purpose=BORROW_HANDOVER&targetId="+UUID.randomUUID(),adminToken,200).size());
    }
    @Test void categoryCanBeFoundAndUpdatedIndependentlyOfLegacyHundredRowLimit()throws Exception{
        String name="zz-phase3-"+UUID.randomUUID();var created=post("/admin/equipment-categories",adminToken,Map.of("name",name,"description","Before"),200);String id=created.get("id").asText();
        var found=get("/admin/views/categories?search="+name+"&size=1",adminToken,200);assertEquals(1,found.get("total").asInt());assertEquals(id,found.get("items").get(0).get("id").asText());
        exchange("PUT","/admin/equipment-categories/"+id,adminToken,Map.of("name",name+"-edited","description","After"),200);assertEquals("After",get("/admin/equipment-categories/"+id,adminToken,200).get("description").asText());
    }
}

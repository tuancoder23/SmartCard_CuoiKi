package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StudentReadModelsTest extends IntegrationSupport {
    @Test void workspaceIsDerivedFromTheAuthenticatedCardAndCannotSelectAnotherStudent()throws Exception{
        var c=card();var other=card();var workspace=get("/user/workspace",c.token,200);
        assertEquals(c.studentId,workspace.get("profile").get("id").asText());assertEquals(c.label,workspace.get("card").get("cardId").asText());
        assertEquals(c.studentId,get("/user/workspace?studentId="+other.studentId,c.token,200).get("profile").get("id").asText());
        get("/user/workspace",adminToken,403);get("/user/workspace",null,401);
    }
    @Test void pagedRequestsStayOwnedEvenWithForgedStudentFilter()throws Exception{
        var own=card();var other=card();String ownEquipment=equipment(),otherEquipment=equipment();
        String ownRequest=borrowRequest(own,ownEquipment,clock.instant().plusSeconds(86400)).get("id").asText();
        borrowRequest(other,otherEquipment,clock.instant().plusSeconds(86400));
        var rows=get("/user/views/requests?studentId="+other.studentId+"&status=PENDING&size=1",own.token,200);
        assertEquals(1,rows.get("total").asInt());assertEquals(ownRequest,rows.at("/items/0/request/id").asText());assertEquals(own.studentId,rows.at("/items/0/request/studentId").asText());
        assertEquals(0,get("/user/views/requests?status=APPROVED",own.token,200).get("total").asInt());
        assertEquals(1,get("/user/workspace",own.token,200).at("/dashboard/pendingRequests").asInt());
    }
    @Test void catalogSearchCategoryAndPaginationAreAppliedByServer()throws Exception{
        var own=card();String id=equipment();var all=get("/user/views/equipment?search=Laptop&size=1&page=0",own.token,200);
        assertEquals(1,all.get("items").size());assertTrue(all.get("total").asInt()>=1);assertEquals(1,all.get("size").asInt());
        var none=get("/user/views/equipment?search="+java.util.UUID.randomUUID(),own.token,200);assertEquals(0,none.get("total").asInt());
        String category=jdbc.queryForObject("SELECT category_id FROM equipment WHERE id=?",String.class,id);
        var categoryRows=get("/user/views/equipment?categoryId="+category,own.token,200);assertEquals(1,categoryRows.get("total").asInt());assertEquals(id,categoryRows.at("/items/0/equipment/id").asText());assertFalse(categoryRows.at("/items/0/categoryName").asText().isBlank());
        var bounded=get("/user/views/categories?page=-1&size=10000",own.token,200);assertEquals(0,bounded.get("page").asInt());assertEquals(100,bounded.get("size").asInt());assertTrue(bounded.get("items").size()<=100);
    }
    @Test void handoverProofMetadataIsScopedToOwnerSessionAndExpires()throws Exception{
        var own=card();var other=card();String eq=equipment(),id=borrowRequest(own,eq,clock.instant().plusSeconds(86400)).get("id").asText();
        post("/admin/borrow-requests/"+id+"/approve",adminToken,null,200);var challenge=challenge(own,"BORROW_HANDOVER",null,id,null);var proof=own.proof(challenge);
        post("/user/transactions/"+proof.challengeId()+"/authorize",own.token,proof,200);
        var ownRows=get("/user/views/requests",own.token,200);assertEquals(proof.challengeId(),ownRows.at("/items/0/handoverProof/id").asText());assertEquals(id,ownRows.at("/items/0/handoverProof/targetId").asText());
        assertEquals(0,get("/user/views/requests?studentId="+own.studentId,other.token,200).get("total").asInt());
        String second=own.login();assertTrue(get("/user/views/requests",second,200).at("/items/0/handoverProof").isNull(),"A new login cannot adopt an old session proof");
    }
    @Test void dashboardAndHistoryReflectPhysicalReturnAndRecordedFees()throws Exception{
        var own=card();var other=card();String eq=equipment();String borrow=handover(own,eq,clock.instant().plusSeconds(3600)).get("id").asText();
        assertEquals(1,get("/user/workspace",own.token,200).at("/dashboard/borrowed").asInt());
        var requested=post("/user/return-requests",own.token,own.proof(challenge(own,"RETURN_REQUEST",null,borrow,null)),200);String returned=requested.get("id").asText();
        assertTrue(get("/user/views/borrows",own.token,200).at("/items/0/borrow/returnedAt").isNull());
        assertEquals(0,get("/user/views/returns",other.token,200).get("total").asInt());
        clock.advance(java.time.Duration.ofHours(25));own.login();adminToken=loginAdmin();var ch=challenge(own,"RETURN_CONFIRMATION",null,borrow,null);var proof=own.proof(ch);post("/user/transactions/"+proof.challengeId()+"/authorize",own.token,proof,200);
        post("/admin/return-requests/"+returned+"/confirm",adminToken,java.util.Map.of("challengeId",proof.challengeId(),"condition","DAMAGED","repairFee",50000,"note","Physical inspection"),200);
        var dashboard=get("/user/workspace",own.token,200).get("dashboard");assertEquals(0,dashboard.get("borrowed").asInt());assertEquals(2,dashboard.get("unpaidViolations").asInt());assertTrue(dashboard.get("unpaidCompensation").decimalValue().compareTo(new java.math.BigDecimal("50000"))>0);
        var history=get("/user/views/history",own.token,200);assertEquals("RETURNED",history.at("/items/0/borrow/status").asText());assertFalse(history.at("/items/0/borrow/returnedAt").isNull());assertEquals(2,history.at("/items/0/violations").size());
        other.login();assertEquals(0,get("/user/views/violations?studentId="+own.studentId,other.token,200).get("total").asInt());assertEquals(2,get("/user/views/violations?status=UNPAID",own.token,200).get("total").asInt());
    }
}

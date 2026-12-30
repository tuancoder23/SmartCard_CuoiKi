package vn.edu.smartcard.backend;

import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AdminPhysicalConfirmationTest extends IntegrationSupport {
    @Test void openApiDefinesAdminInspectionWithoutCardProof()throws Exception{
        String document=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v3/api-docs")).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()).andReturn().getResponse().getContentAsString();
        var api=json.readTree(document);var dto=api.at("/components/schemas/vn.edu.smartcard.backend.borrowing.BorrowService.Confirmation/properties");assertTrue(dto.has("physicallyChecked"));assertTrue(dto.has("note"));assertFalse(dto.has("challengeId"));
        if(Boolean.getBoolean("smartcard.exportAdminConfirmationApi"))java.nio.file.Files.writeString(java.nio.file.Path.of("..","docs","OPENAPI_ADMIN_CONFIRMATION.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(api));
    }
    @Test void adminHandsOverAndReceivesWithoutSecondStudentProofAndAuditsEverything()throws Exception{
        var c=card();String eq=equipment(),request=borrowRequest(c,eq,clock.instant().plusSeconds(86400)).path("id").asText();
        post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);
        long proofs=jdbc.queryForObject("SELECT COUNT(*) FROM auth_challenges WHERE card_id=?",Long.class,c.cardId);
        String borrow=post("/admin/borrow-requests/"+request+"/handover",adminToken,inspection(),200).path("id").asText();
        assertEquals(proofs,jdbc.queryForObject("SELECT COUNT(*) FROM auth_challenges WHERE card_id=?",Long.class,c.cardId));
        assertNull(jdbc.queryForObject("SELECT handover_authorization_id FROM borrow_records WHERE id=?",String.class,borrow));
        audit("EQUIPMENT_HANDED_OVER",borrow,c.studentId,eq,request,"equipment=RESERVED","equipment=BORROWED");
        post("/admin/borrow-requests/"+request+"/handover",adminToken,inspection(),409);
        var proof=c.proof(challenge(c,"RETURN_REQUEST",null,borrow,null));String rr=post("/user/return-requests",c.token,proof,200).path("id").asText();
        proofs=jdbc.queryForObject("SELECT COUNT(*) FROM auth_challenges WHERE card_id=?",Long.class,c.cardId);
        post("/admin/return-requests/"+rr+"/confirm",adminToken,returned("GOOD"),200);
        assertEquals(proofs,jdbc.queryForObject("SELECT COUNT(*) FROM auth_challenges WHERE card_id=?",Long.class,c.cardId));
        assertEquals("AVAILABLE",jdbc.queryForObject("SELECT status FROM equipment WHERE id=?",String.class,eq));
        assertNull(jdbc.queryForObject("SELECT confirmation_authorization_id FROM return_requests WHERE id=?",String.class,rr));
        audit("EQUIPMENT_RETURN_CONFIRMED",rr,c.studentId,eq,rr,"borrow=BORROWED","equipment=AVAILABLE");
        post("/admin/return-requests/"+rr+"/confirm",adminToken,returned("GOOD"),409);
    }
    void audit(String action,String entity,String student,String equipment,String request,String before,String after){
        var row=jdbc.queryForMap("SELECT * FROM audit_logs WHERE action=? AND entity_id=?",action,entity);
        assertEquals(actor(adminToken).principalId(),row.get("actor_id"));assertEquals(student,row.get("student_id"));assertEquals(equipment,row.get("equipment_id"));assertEquals(request,row.get("business_request_id"));
        assertTrue(row.get("before_state").toString().contains(before));assertTrue(row.get("after_state").toString().contains(after));assertFalse(row.get("note").toString().isBlank());assertNotNull(row.get("created_at"));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action=? AND entity_id=?",Integer.class,action,entity));
    }
    @Test void checkboxNotesAdminRoleAndApprovalAreEnforcedByBackend()throws Exception{
        var c=card();String request=borrowRequest(c,equipment(),clock.instant().plusSeconds(86400)).path("id").asText(),path="/admin/borrow-requests/"+request+"/handover";
        post(path,null,inspection(),401);post(path,c.token,inspection(),403);post(path,adminToken,inspection(),409);
        post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);
        post(path,adminToken,Map.of("note","Checked"),400);post(path,adminToken,Map.of("physicallyChecked",false,"note","Checked"),400);post(path,adminToken,Map.of("physicallyChecked",true,"note"," "),400);
        post(path,adminToken,Map.of("challengeId",UUID.randomUUID(),"physicallyChecked",true,"note","Checked"),400);
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_records WHERE request_id=?",Integer.class,request));
        String b=post(path,adminToken,inspection(),200).path("id").asText();String rr=post("/user/return-requests",c.token,c.proof(challenge(c,"RETURN_REQUEST",null,b,null)),200).path("id").asText();
        String confirm="/admin/return-requests/"+rr+"/confirm";post(confirm,c.token,returned("GOOD"),403);post(confirm,adminToken,Map.of("physicallyChecked",false,"condition","GOOD","note","Checked"),400);post(confirm,adminToken,Map.of("condition","GOOD","note","Checked"),400);
    }
    @Test void handoverDoesNotDependOnAnotherStudentLoginOrFreshChallenge()throws Exception{
        var c=card();String request=borrowRequest(c,equipment(),clock.instant().plusSeconds(172800)).path("id").asText();post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);
        post("/auth/logout",c.token,null,200);clock.advance(Duration.ofMinutes(31));adminToken=loginAdmin();
        post("/admin/borrow-requests/"+request+"/handover",adminToken,inspection(),200);
    }
    @Test void oldAdminProofPurposesCannotBeIssuedAndRequestSignaturesRemainRequired()throws Exception{
        var c=card();String eq=equipment();post("/user/borrow-requests",c.token,inspection(),400);
        for(String purpose:List.of("BORROW_HANDOVER","RETURN_CONFIRMATION"))post("/user/transactions/challenge",c.token,new vn.edu.smartcard.backend.auth.TransactionAuthorizer.Input(purpose,eq,null,null,"",null,null),400);
        var ch=challenge(c,"BORROW_REQUEST",eq,null,clock.instant().plusSeconds(86400));byte[] payload=Base64.getDecoder().decode(ch.path("apduData").asText());
        assertEquals(0x6982,c.client.send(0x52,payload).getSW());
        byte[] wrong=c.pin.clone();wrong[0]=(byte)(wrong[0]=='9'?'0':wrong[0]+1);assertNotEquals(0x9000,c.client.send(0x20,wrong).getSW());assertEquals(0x6982,c.client.send(0x52,payload).getSW());
        post("/user/borrow-requests",c.token,c.proof(ch),200);
    }
}

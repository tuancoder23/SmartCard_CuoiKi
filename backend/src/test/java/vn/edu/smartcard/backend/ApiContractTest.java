package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.util.*;
class ApiContractTest extends IntegrationSupport {
    @org.springframework.beans.factory.annotation.Autowired org.springframework.transaction.PlatformTransactionManager manager;
    @Test void openApiExposesAuthenticatedDtosAndPublicLoginWithoutEntitySecrets()throws Exception {
        String body=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();var api=json.readTree(body);assertTrue(api.get("paths").has("/api/v1/user/transactions/challenge"));assertTrue(api.at("/components/securitySchemes").has("bearerAuth"));assertEquals(0,api.at("/paths/~1api~1v1~1admin~1auth~1login/post/security").size());assertFalse(body.contains("passwordHash"));assertFalse(body.contains("tokenHash"));
        String student=api.at("/paths/~1api~1v1~1admin~1students/post/requestBody/content/application~1json/schema/$ref").asText();String equipment=api.at("/paths/~1api~1v1~1admin~1equipment/post/requestBody/content/application~1json/schema/$ref").asText();assertNotEquals(student,equipment);assertTrue(api.at(student.substring(1)).get("properties").has("studentCode"));assertTrue(api.at(equipment.substring(1)).get("properties").has("equipmentCode"));
    }
    @Test void dashboardAndAuditAreAvailableToAdminAndPaginated()throws Exception {
        get("/admin/dashboard",adminToken,200);var logs=get("/admin/audit-logs?page=0&size=1",adminToken,200);assertTrue(logs.get("items").size()<=1);assertTrue(logs.get("total").asLong()>0);assertFalse(logs.toString().contains(PASSWORD));assertFalse(logs.toString().contains(adminToken));
    }
    @Test void unknownJsonAndInvalidStudentDataProduceStableErrors()throws Exception {
        var result=post("/admin/students",adminToken,Map.of("studentCode","BAD","unknownField","value"),400);assertEquals("INVALID_REQUEST",result.get("code").asText());assertFalse(result.has("trace"));
    }
    @Test void forgedActorCannotEscalateAUserSessionInServiceCalls()throws Exception {
        TestCard c=card();var real=actor(c.token);var fake=new vn.edu.smartcard.backend.auth.Actor(real.sessionId(),"ADMIN",real.principalId(),real.cardId(),real.studentId());
        var transaction=new org.springframework.transaction.support.TransactionTemplate(manager);
        var error=assertThrows(vn.edu.smartcard.backend.common.DomainError.class,()->transaction.execute(tx->auth.live(fake)));assertEquals("SESSION_INVALID",error.code);
        get("/admin/cards",c.token,403);
    }
    @Test void invalidPaginationAndUnknownResourcesUseClientErrors()throws Exception {assertEquals("INVALID_REQUEST",get("/admin/students?page=abc",adminToken,400).get("code").asText());assertEquals("NOT_FOUND",get("/admin/nonexistent-endpoint",adminToken,404).get("code").asText());}
}

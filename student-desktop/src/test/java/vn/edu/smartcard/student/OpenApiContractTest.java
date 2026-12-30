package vn.edu.smartcard.student;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.*;
import vn.edu.smartcard.student.dto.ApiDtos.*;
import java.nio.file.*;
import java.util.*;

/** Independent snapshot exported from the running real Backend, not generated from client DTOs. */
class OpenApiContractTest {
 private JsonNode api()throws Exception{return new ObjectMapper().readTree(Files.readString(Path.of("..","docs","OPENAPI_PHASE4.json")));}
 @Test void clientReadDtosMatchLiveBackendSchemaFields()throws Exception{
  Map<Class<?>,String> mappings=Map.ofEntries(
   Map.entry(Login.class,"auth.AuthService.SessionView"),Map.entry(Actor.class,"auth.Actor"),Map.entry(Challenge.class,"auth.CardLoginService.ChallengeView"),
   Map.entry(Profile.class,"student.StudentService.View"),Map.entry(Card.class,"card.CardService.CardView"),Map.entry(Category.class,"equipment.EquipmentService.CategoryView"),Map.entry(Equipment.class,"equipment.EquipmentService.View"),
   Map.entry(Eligibility.class,"borrowing.EligibilityService.Eligibility"),Map.entry(Request.class,"borrowing.WorkflowViews.RequestView"),Map.entry(Borrow.class,"borrowing.WorkflowViews.RecordView"),Map.entry(Return.class,"borrowing.WorkflowViews.ReturnView"),Map.entry(Violation.class,"violation.ViolationService.View"),
   Map.entry(Workspace.class,"student.StudentReadModels.Workspace"),Map.entry(Dashboard.class,"student.StudentReadModels.Dashboard"),Map.entry(EquipmentRow.class,"student.StudentReadModels.EquipmentRow"),Map.entry(RequestRow.class,"student.StudentReadModels.RequestRow"),Map.entry(BorrowRow.class,"student.StudentReadModels.BorrowRow"),Map.entry(ReturnRow.class,"student.StudentReadModels.ReturnRow"),Map.entry(ViolationRow.class,"student.StudentReadModels.ViolationRow"),Map.entry(ProofStatus.class,"student.StudentReadModels.ProofStatus"));
  JsonNode schemas=api().path("components").path("schemas");for(var mapping:mappings.entrySet()){JsonNode schema=schemas.path("vn.edu.smartcard.backend."+mapping.getValue());assertFalse(schema.isMissingNode(),mapping.getValue());Set<String> actual=new TreeSet<>();schema.path("properties").fieldNames().forEachRemaining(actual::add);Set<String> client=new TreeSet<>();Arrays.stream(mapping.getKey().getRecordComponents()).map(java.lang.reflect.RecordComponent::getName).forEach(client::add);assertEquals(actual,client,mapping.getKey().getSimpleName());}
 }
 @Test void newReadRoutesAndAllProofRoutesExistInExportedContract()throws Exception{JsonNode paths=api().path("paths");for(String route:List.of("workspace","views/categories","views/equipment","views/requests","views/borrows","views/history","views/returns","views/violations"))assertFalse(paths.path("/api/v1/user/"+route).path("get").isMissingNode(),route);for(String route:List.of("/card/auth/challenge","/card/auth/verify","/user/transactions/challenge","/user/transactions/{id}/authorize","/user/borrow-requests","/user/return-requests"))assertFalse(paths.path("/api/v1"+route).path("post").isMissingNode(),route);}
}

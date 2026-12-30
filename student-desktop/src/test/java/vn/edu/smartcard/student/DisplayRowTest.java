package vn.edu.smartcard.student;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import vn.edu.smartcard.student.dto.ApiDtos.*;
import vn.edu.smartcard.student.viewmodel.DisplayRow;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;

class DisplayRowTest {
 private final Equipment equipment=new Equipment("e","EQ1","cat","Projector","desc","serial",BigDecimal.TEN,"GOOD","BORROWED");
 @Test void requestKeepsReasonAndSubmissionTimeEvenWithProof(){
  Instant at=Instant.parse("2026-12-30T00:00:00Z");
  Request request=new Request("r","s","c","e","Workshop",at,at.plusSeconds(86400),"APPROVED",null,null);
  DisplayRow row=DisplayRow.request(new RequestRow(request,equipment,"Lab",at,new ProofStatus("proof","BORROW_HANDOVER","r",at.plusSeconds(60))));
  assertTrue(row.cell(5).contains("Workshop"));assertTrue(row.cell(5).contains("Gửi lúc"));assertTrue(row.cell(5).contains("Chờ Admin"));assertFalse(row.cell(5).contains("hạn "));
 }
 @Test void borrowedRowShowsPendingReturnAndTimeRemaining(){
  Instant at=Instant.now();Borrow borrow=new Borrow("b","r","s","e",at,at.plusSeconds(86400),null,"GOOD",null,"BORROWED");
  Return returned=new Return("ret","b","PENDING",at,null,null,false,null);
  DisplayRow row=DisplayRow.borrow(new BorrowRow(borrow,equipment,"Lab",returned,null,List.of()));
  assertTrue(row.cell(5).contains("Còn"));assertTrue(row.cell(5).contains("Yêu cầu trả"));
 }
}

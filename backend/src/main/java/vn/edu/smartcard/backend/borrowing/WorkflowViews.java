package vn.edu.smartcard.backend.borrowing;
import java.time.Instant;
import vn.edu.smartcard.backend.returning.ReturnRequest;
public final class WorkflowViews {
    private WorkflowViews(){}
    public record RequestView(String id,String studentId,String cardId,String equipmentId,String reason,Instant expectedBorrowAt,Instant expectedReturnAt,String status,Instant reservationExpiresAt,String rejectionReason){}
    public record RecordView(String id,String requestId,String studentId,String equipmentId,Instant borrowedAt,Instant dueAt,Instant returnedAt,String conditionBefore,String conditionAfter,String status){}
    public record ReturnView(String id,String borrowId,String status,Instant requestedAt,Instant inspectedAt,String inspectedCondition,boolean exceptional,String exceptionReason){}
    public static RequestView request(BorrowRequest r){return new RequestView(r.id,r.studentId,r.cardId,r.equipmentId,r.reason,r.expectedBorrowAt,r.expectedReturnAt,r.status,r.reservationExpiresAt,r.rejectionReason);}
    public static RecordView record(BorrowRecord r){return new RecordView(r.id,r.requestId,r.studentId,r.equipmentId,r.borrowedAt,r.dueAt,r.returnedAt,r.conditionBefore,r.conditionAfter,r.status);}
    public static ReturnView returned(ReturnRequest r){return new ReturnView(r.id,r.borrowId,r.status,r.requestedAt,r.inspectedAt,r.inspectedCondition,r.exceptional,r.exceptionReason);}
}

package vn.edu.smartcard.backend.borrowing;
import org.springframework.stereotype.Service;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.config.Policies;
import vn.edu.smartcard.backend.student.Student;
import vn.edu.smartcard.backend.violation.Violation;
import vn.edu.smartcard.backend.equipment.Equipment;
import java.time.*;
import java.util.*;
@Service
public class EligibilityService {
    public record Eligibility(boolean eligible,List<String> reasons,long currentlyBorrowed,long reserved,int maximum){}
    private final JpaStore db;private final Policies policies;private final Clock clock;
    public EligibilityService(JpaStore db,Policies policies,Clock clock){this.db=db;this.policies=policies;this.clock=clock;}
    public Eligibility check(String studentId,Equipment equipment,Instant expectedBorrow,Instant due,String ownReservation){
        Student student=db.get(Student.class,studentId);List<String> reasons=new ArrayList<>();
        if(!"ACTIVE".equals(student.status))reasons.add("STUDENT_NOT_ACTIVE");
        long open=db.count(BorrowRecord.class,"where r.studentId=:s and r.returnedAt is null",Map.of("s",studentId));
        long reserved=db.count(BorrowRequest.class,"where r.studentId=:s and r.status='APPROVED'",Map.of("s",studentId));
        if(ownReservation!=null)reserved--;
        if(open+reserved>=policies.number("max_borrowed"))reasons.add("BORROW_LIMIT_EXCEEDED");
        if(db.count(BorrowRecord.class,"where r.studentId=:s and r.returnedAt is null and r.dueAt<:n",Map.of("s",studentId,"n",clock.instant()))>0)reasons.add("OVERDUE_EQUIPMENT");
        if(db.count(Violation.class,"where r.paymentStatus='UNPAID' and r.borrowId in (select b.id from BorrowRecord b where b.studentId=:s)",Map.of("s",studentId))>0)reasons.add("UNPAID_COMPENSATION");
        if(equipment!=null && !(ownReservation==null?"AVAILABLE":"RESERVED").equals(equipment.status))reasons.add("EQUIPMENT_UNAVAILABLE");
        if(due!=null){Instant from=expectedBorrow==null?clock.instant():expectedBorrow;if(!due.isAfter(clock.instant()) || !due.isAfter(from) || Duration.between(from,due).compareTo(Duration.ofDays(policies.number("max_borrow_days")))>0)reasons.add("INVALID_BORROW_PERIOD");}
        return new Eligibility(reasons.isEmpty(),List.copyOf(reasons),open,reserved,policies.number("max_borrowed"));
    }
    public void require(String studentId,Equipment equipment,Instant from,Instant due,String reservation){Eligibility e=check(studentId,equipment,from,due,reservation);if(!e.eligible())throw new DomainError(e.reasons().getFirst(),409);}
}

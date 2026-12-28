package vn.edu.smartcard.backend.violation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.borrowing.BorrowRecord;
import vn.edu.smartcard.backend.audit.AuditService;
import java.math.*;
import java.time.*;
import java.util.*;
@Service @Transactional
public class ViolationService {
    public record View(String id,String borrowId,String type,String description,long overdueDays,BigDecimal compensationFee,BigDecimal appliedRate,String paymentStatus,Instant paidAt){}
    private final JpaStore db;private final AuthService auth;private final Clock clock;private final AuditService audit;
    public ViolationService(JpaStore db,AuthService auth,Clock clock,AuditService audit){this.db=db;this.auth=auth;this.clock=clock;this.audit=audit;}
    public static View view(Violation v){return new View(v.id,v.borrowId,v.violationType,v.description,v.overdueDays,v.compensationFee,v.appliedRate,v.paymentStatus,v.paidAt);}
    public void record(Actor actor,BorrowRecord borrow,String type,String description,long days,BigDecimal fee,BigDecimal rate){
        if(db.count(Violation.class,"where r.borrowId=:b and r.violationType=:t",Map.of("b",borrow.id,"t",type))>0)return;
        if(!type.equals("OVERDUE"))DomainError.require(db.count(Violation.class,"where r.borrowId=:b and r.violationType in ('LOST','DAMAGED')",Map.of("b",borrow.id))==0,"DAMAGE_ALREADY_RECORDED");
        DomainError.require(fee.signum()>=0 && fee.compareTo(new BigDecimal("999999999999.99"))<=0,"COMPENSATION_OUT_OF_RANGE");
        Violation v=new Violation();v.borrowId=borrow.id;v.violationType=type;v.description=description;v.overdueDays=days;v.compensationFee=fee.setScale(2,RoundingMode.HALF_UP);v.appliedRate=rate.setScale(2,RoundingMode.HALF_UP);v.paymentStatus=fee.signum()==0?"RESOLVED":"UNPAID";v.createdBy=actor.principalId();db.add(v);audit.event(actor,"VIOLATION_RECORDED","Violation",v.id);
    }
    public View settle(Actor actor,String id){auth.admin(actor);Violation v=db.lock(Violation.class,id);if(v.paymentStatus.equals("UNPAID")){v.paymentStatus="PAID";v.paidAt=clock.instant();audit.event(actor,"COMPENSATION_SETTLED","Violation",id);}return view(v);}
    public PageView<View> list(Actor actor,int page,int size){auth.live(actor);String where=actor.admin()?"":"where r.borrowId in (select b.id from BorrowRecord b where b.studentId=:s)";var params=actor.admin()?Map.<String,Object>of():Map.<String,Object>of("s",actor.studentId());return new PageView<>(db.list(Violation.class,where+" order by r.createdAt desc",params,page,size).stream().map(ViolationService::view).toList(),page,size,db.count(Violation.class,where,params));}
}

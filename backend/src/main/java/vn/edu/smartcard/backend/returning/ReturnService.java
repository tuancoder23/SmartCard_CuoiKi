package vn.edu.smartcard.backend.returning;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.card.SmartCard;
import vn.edu.smartcard.backend.student.Student;
import vn.edu.smartcard.backend.borrowing.*;
import vn.edu.smartcard.backend.equipment.Equipment;
import vn.edu.smartcard.backend.violation.ViolationService;
import vn.edu.smartcard.backend.audit.AuditService;
import vn.edu.smartcard.backend.config.Policies;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import java.math.BigDecimal;
@Service @Transactional
public class ReturnService {
    public record Confirmation(@NotNull @AssertTrue Boolean physicallyChecked,@NotBlank @Pattern(regexp="GOOD|DAMAGED|LOST") String condition,@DecimalMin("0.00") @Digits(integer=12,fraction=2) BigDecimal repairFee,@NotBlank @Size(max=1000) String note,@Size(max=1000) String exceptionReason){}
    private final JpaStore db;private final AuthService auth;private final TransactionAuthorizer authorizer;private final Clock clock;private final Policies policies;private final AuditService audit;private final ViolationService violations;
    public ReturnService(JpaStore db,AuthService auth,TransactionAuthorizer authorizer,Clock clock,Policies policies,AuditService audit,ViolationService violations){this.db=db;this.auth=auth;this.authorizer=authorizer;this.clock=clock;this.policies=policies;this.audit=audit;this.violations=violations;}
    public WorkflowViews.ReturnView request(Actor actor,CardLoginController.Proof input){
        var claim=authorizer.claim(actor,input.challengeId(),input.signature(),"RETURN_REQUEST",true);if(claim.replay())return WorkflowViews.returned(db.get(ReturnRequest.class,claim.challenge().resultId));
        BorrowRecord b=db.lock(BorrowRecord.class,claim.context().targetId());if(!b.studentId.equals(actor.studentId()))throw new DomainError("FORBIDDEN",403);DomainError.require(b.returnedAt==null,"BORROW_ALREADY_RETURNED");DomainError.require(b.equipmentId.equals(claim.context().equipmentId()),"RETURN_CONTEXT_MISMATCH");
        ReturnRequest r=new ReturnRequest();r.borrowId=b.id;r.authorizationChallengeId=claim.challenge().id;r.requestedAt=clock.instant();r.status="PENDING";db.add(r);authorizer.consume(claim,r.id,input.signature());db.flush();audit.event(actor,"RETURN_REQUESTED","ReturnRequest",r.id);return WorkflowViews.returned(r);
    }
    public WorkflowViews.ReturnView confirm(Actor actor,String id,Confirmation input){
        auth.admin(actor);AdminInspection.require(input.physicallyChecked(),input.note());ReturnRequest hint=db.get(ReturnRequest.class,id);
        BorrowRecord b=db.lock(BorrowRecord.class,hint.borrowId);ReturnRequest r=db.lock(ReturnRequest.class,id);DomainError.require(r.status.equals("PENDING") && b.returnedAt==null,"RETURN_ALREADY_CONFIRMED");
        BorrowRequest original=db.get(BorrowRequest.class,b.requestId);DomainError.require(original.studentId.equals(b.studentId) && original.equipmentId.equals(b.equipmentId) && db.get(SmartCard.class,original.cardId).studentId.equals(b.studentId),"RETURN_CONTEXT_MISMATCH");
        finish(actor,r,b,input,false);return WorkflowViews.returned(r);
    }
    public WorkflowViews.ReturnView exceptional(Actor actor,String borrowId,Confirmation input){
        auth.admin(actor);AdminInspection.require(input.physicallyChecked(),input.note());BorrowRecord hint=db.get(BorrowRecord.class,borrowId);BorrowRequest original=db.get(BorrowRequest.class,hint.requestId);SmartCard card=db.lock(SmartCard.class,original.cardId);Student student=db.lock(Student.class,hint.studentId);
        boolean unavailable=!"ACTIVE".equals(card.status) || card.expiredAt==null || !clock.instant().isBefore(card.expiredAt) || !"ACTIVE".equals(student.status);
        DomainError.require(unavailable,"EXCEPTION_REQUIRES_UNAVAILABLE_CARD");DomainError.require(input.exceptionReason()!=null && input.exceptionReason().strip().length()>=10,"EXCEPTION_IDENTITY_REASON_REQUIRED");
        BorrowRecord b=db.lock(BorrowRecord.class,borrowId);DomainError.require(b.returnedAt==null,"BORROW_ALREADY_RETURNED");
        ReturnRequest found=db.one(ReturnRequest.class,"where r.borrowId=:b and r.status='PENDING'",Map.of("b",borrowId)).orElse(null);ReturnRequest r=found==null?new ReturnRequest():db.lock(ReturnRequest.class,found.id);
        if(found==null){r.borrowId=b.id;r.requestedAt=clock.instant();r.status="PENDING";db.add(r);}
        finish(actor,r,b,input,true);return WorkflowViews.returned(r);
    }
    private void finish(Actor actor,ReturnRequest r,BorrowRecord b,Confirmation i,boolean exceptional){
        Equipment e=db.lock(Equipment.class,b.equipmentId);DomainError.require(e.status.equals("BORROWED"),"EQUIPMENT_STATE_CONFLICT");
        if(i.condition().equals("DAMAGED"))DomainError.require(i.repairFee()!=null,"REPAIR_FEE_REQUIRED");
        String before="request="+r.status+";borrow="+b.status+";equipment="+e.status;
        Instant now=clock.instant();r.inspectedAt=now;r.inspectedBy=actor.principalId();r.inspectedCondition=i.condition();r.note=i.note();r.status="COMPLETED";r.exceptional=exceptional;r.exceptionReason=exceptional?i.exceptionReason():null;
        b.returnedAt=now;b.conditionAfter=i.condition();b.receivedBy=actor.principalId();b.status=i.condition().equals("LOST")?"LOST":"RETURNED";e.physicalCondition=i.condition();e.status=switch(i.condition()){case "GOOD"->"AVAILABLE";case "DAMAGED"->"MAINTENANCE";default->"LOST";};
        long overdueDays=vn.edu.smartcard.backend.violation.CompensationCalculator.overdueDays(b.dueAt,now);
        if(overdueDays>0){BigDecimal rate=policies.money("overdue_daily_fee");violations.record(actor,b,"OVERDUE","Overdue at physical return",overdueDays,rate.multiply(BigDecimal.valueOf(overdueDays)),rate);}
        if(i.condition().equals("DAMAGED"))violations.record(actor,b,"DAMAGED","Repair cost confirmed by administrator",0,i.repairFee(),i.repairFee());
        if(i.condition().equals("LOST")){BigDecimal multiplier=policies.money("loss_multiplier");violations.record(actor,b,"LOST","Loss confirmed by administrator",0,e.replacementValue.multiply(multiplier),multiplier);}
        db.flush();audit.inspection(actor,exceptional?"EXCEPTIONAL_RETURN_WITHOUT_CARD_PROOF":"EQUIPMENT_RETURN_CONFIRMED","ReturnRequest",r.id,b.studentId,e.id,r.id,before,"request=COMPLETED;borrow="+b.status+";equipment="+e.status,i.note(),now);
    }
    public PageView<WorkflowViews.ReturnView> list(Actor actor,int page,int size){auth.live(actor);String where=actor.admin()?"":"where r.borrowId in (select b.id from BorrowRecord b where b.studentId=:s)";var p=actor.admin()?Map.<String,Object>of():Map.<String,Object>of("s",actor.studentId());return new PageView<>(db.list(ReturnRequest.class,where+" order by r.requestedAt desc",p,page,size).stream().map(WorkflowViews::returned).toList(),page,size,db.count(ReturnRequest.class,where,p));}
}

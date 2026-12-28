package vn.edu.smartcard.backend.borrowing;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.card.SmartCard;
import vn.edu.smartcard.backend.student.Student;
import vn.edu.smartcard.backend.equipment.Equipment;
import vn.edu.smartcard.backend.audit.AuditService;
import vn.edu.smartcard.backend.config.Policies;
import java.time.*;
import java.util.*;
@Service @Transactional
public class BorrowService {
    private final JpaStore db;private final AuthService auth;private final TransactionAuthorizer authorizer;private final EligibilityService eligibility;private final Clock clock;private final Policies policies;private final AuditService audit;
    public BorrowService(JpaStore db,AuthService auth,TransactionAuthorizer authorizer,EligibilityService eligibility,Clock clock,Policies policies,AuditService audit){this.db=db;this.auth=auth;this.authorizer=authorizer;this.eligibility=eligibility;this.clock=clock;this.policies=policies;this.audit=audit;}
    public WorkflowViews.RequestView request(Actor actor,CardLoginController.Proof input){
        var claim=authorizer.claim(actor,input.challengeId(),input.signature(),"BORROW_REQUEST",true);if(claim.replay())return WorkflowViews.request(db.get(BorrowRequest.class,claim.challenge().resultId));
        var ctx=claim.context();Equipment equipment=db.lock(Equipment.class,ctx.equipmentId());eligibility.require(actor.studentId(),equipment,ctx.expectedBorrowAt(),ctx.expectedReturnAt(),null);
        BorrowRequest r=new BorrowRequest();r.studentId=actor.studentId();r.cardId=actor.cardId();r.equipmentId=equipment.id;r.authorizationChallengeId=claim.challenge().id;r.reason=ctx.reason();r.expectedBorrowAt=ctx.expectedBorrowAt();r.expectedReturnAt=ctx.expectedReturnAt();r.requestedAt=clock.instant();r.status="PENDING";db.add(r);authorizer.consume(claim,r.id,input.signature());db.flush();audit.event(actor,"BORROW_REQUESTED","BorrowRequest",r.id);return WorkflowViews.request(r);
    }
    private BorrowRequest lockRequest(String id){
        BorrowRequest hint=db.get(BorrowRequest.class,id);SmartCard card=db.lock(SmartCard.class,hint.cardId);db.lock(Student.class,hint.studentId);return db.lock(BorrowRequest.class,id);
    }
    private void cardActive(BorrowRequest r){SmartCard card=db.get(SmartCard.class,r.cardId);DomainError.require("ACTIVE".equals(card.status) && card.expiredAt!=null && clock.instant().isBefore(card.expiredAt),"CARD_NOT_ACTIVE");}
    public WorkflowViews.RequestView approve(Actor actor,String id){
        auth.admin(actor);BorrowRequest r=lockRequest(id);if(r.status.equals("APPROVED"))return WorkflowViews.request(r);DomainError.require(r.status.equals("PENDING"),"REQUEST_NOT_PENDING");cardActive(r);Equipment e=db.lock(Equipment.class,r.equipmentId);eligibility.require(r.studentId,e,r.expectedBorrowAt,r.expectedReturnAt,null);
        r.status="APPROVED";r.approvedBy=actor.principalId();r.approvedAt=clock.instant();r.reservationExpiresAt=clock.instant().plusSeconds(policies.number("reservation_minutes")*60L);e.status="RESERVED";audit.event(actor,"BORROW_APPROVED","BorrowRequest",id);return WorkflowViews.request(r);
    }
    public WorkflowViews.RequestView reject(Actor actor,String id,String reason){auth.admin(actor);BorrowRequest r=lockRequest(id);DomainError.require(r.status.equals("PENDING"),"REQUEST_NOT_PENDING");r.status="REJECTED";r.approvedBy=actor.principalId();r.rejectionReason=reason;audit.event(actor,"BORROW_REJECTED","BorrowRequest",id);return WorkflowViews.request(r);}
    public WorkflowViews.RequestView cancel(Actor actor,String id){auth.live(actor);BorrowRequest r=lockRequest(id);own(actor,r.studentId);DomainError.require(Set.of("PENDING","APPROVED").contains(r.status),"REQUEST_NOT_CANCELLABLE");if(r.status.equals("APPROVED")){Equipment e=db.lock(Equipment.class,r.equipmentId);DomainError.require(e.status.equals("RESERVED"),"EQUIPMENT_STATE_CONFLICT");e.status="AVAILABLE";}r.status="CANCELLED";audit.event(actor,"BORROW_CANCELLED","BorrowRequest",id);return WorkflowViews.request(r);}
    public WorkflowViews.RecordView handover(Actor actor,String id,String challengeId){
        auth.admin(actor);BorrowRequest r=lockRequest(id);
        if(r.status.equals("FULFILLED")){BorrowRecord record=db.one(BorrowRecord.class,"where r.requestId=:id",Map.of("id",id)).orElseThrow(DomainError::missing);DomainError.require(record.handoverAuthorizationId.equals(challengeId),"HANDOVER_PROOF_MISMATCH");return WorkflowViews.record(record);}
        DomainError.require(r.status.equals("APPROVED"),"REQUEST_NOT_APPROVED");DomainError.require(r.reservationExpiresAt!=null && clock.instant().isBefore(r.reservationExpiresAt),"RESERVATION_EXPIRED");cardActive(r);
        var claim=authorizer.administrativeClaim(challengeId,"BORROW_HANDOVER",id);DomainError.require(claim.context().studentId().equals(r.studentId) && claim.context().cardId().equals(r.cardId) && claim.context().equipmentId().equals(r.equipmentId) && claim.context().expectedReturnAt().equals(r.expectedReturnAt),"HANDOVER_CONTEXT_MISMATCH");
        Equipment e=db.lock(Equipment.class,r.equipmentId);eligibility.require(r.studentId,e,clock.instant(),r.expectedReturnAt,r.id);
        BorrowRecord b=new BorrowRecord();b.requestId=r.id;b.studentId=r.studentId;b.equipmentId=e.id;b.handoverAuthorizationId=challengeId;b.borrowedAt=clock.instant();b.dueAt=r.expectedReturnAt;b.conditionBefore=e.physicalCondition;b.status="BORROWED";b.deliveredBy=actor.principalId();db.add(b);r.status="FULFILLED";e.status="BORROWED";authorizer.consume(claim,b.id,null);db.flush();audit.event(actor,"EQUIPMENT_HANDED_OVER","BorrowRecord",b.id);return WorkflowViews.record(b);
    }
    public PageView<WorkflowViews.RequestView> requests(Actor actor,int page,int size){auth.live(actor);String where=actor.admin()?"":"where r.studentId=:s";var p=actor.admin()?Map.<String,Object>of():Map.<String,Object>of("s",actor.studentId());return new PageView<>(db.list(BorrowRequest.class,where+" order by r.requestedAt desc",p,page,size).stream().map(WorkflowViews::request).toList(),page,size,db.count(BorrowRequest.class,where,p));}
    public WorkflowViews.RequestView get(Actor actor,String id){auth.live(actor);BorrowRequest r=db.get(BorrowRequest.class,id);own(actor,r.studentId);return WorkflowViews.request(r);}
    public PageView<WorkflowViews.RecordView> records(Actor actor,int page,int size){auth.live(actor);String where=actor.admin()?"":"where r.studentId=:s";var p=actor.admin()?Map.<String,Object>of():Map.<String,Object>of("s",actor.studentId());return new PageView<>(db.list(BorrowRecord.class,where+" order by r.borrowedAt desc",p,page,size).stream().map(WorkflowViews::record).toList(),page,size,db.count(BorrowRecord.class,where,p));}
    public EligibilityService.Eligibility eligibility(Actor actor,String equipmentId){auth.live(actor);return eligibility.check(actor.studentId(),equipmentId==null?null:db.get(Equipment.class,equipmentId),null,null,null);}
    private void own(Actor a,String id){if(!a.admin() && !a.studentId().equals(id))throw new DomainError("FORBIDDEN",403);}
}

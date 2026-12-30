package vn.edu.smartcard.backend.student;

import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.card.*;
import vn.edu.smartcard.backend.equipment.*;
import vn.edu.smartcard.backend.borrowing.*;
import vn.edu.smartcard.backend.returning.*;
import vn.edu.smartcard.backend.violation.*;
import vn.edu.smartcard.backend.common.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;

/** Student-owned read models. Identity always comes from the validated USER session. */
@RestController @RequestMapping("/api/v1/user") @Transactional
public class StudentReadModels {
    public record Filter(String search,String status,String categoryId,Integer page,Integer size){}
    public record Dashboard(long borrowed,long pendingRequests,long approvedRequests,long overdue,long unpaidViolations,BigDecimal unpaidCompensation,EligibilityService.Eligibility eligibility,Instant serverTime){}
    public record Workspace(StudentService.View profile,CardService.CardView card,Dashboard dashboard){}
    public record EquipmentRow(EquipmentService.View equipment,String categoryName){}
    public record ProofStatus(String id,String purpose,String targetId,Instant expiresAt){}
    public record RequestRow(WorkflowViews.RequestView request,EquipmentService.View equipment,String categoryName,Instant requestedAt,ProofStatus handoverProof){}
    public record BorrowRow(WorkflowViews.RecordView borrow,EquipmentService.View equipment,String categoryName,WorkflowViews.ReturnView returned,ProofStatus returnProof,List<ViolationService.View> violations){}
    public record ReturnRow(WorkflowViews.ReturnView returned,WorkflowViews.RecordView borrow,EquipmentService.View equipment,String categoryName,ProofStatus confirmationProof){}
    public record ViolationRow(ViolationService.View violation,EquipmentService.View equipment,String categoryName,Instant createdAt){}
    private final JpaStore db;private final AuthService auth;private final CardService cards;private final EligibilityService eligibility;private final Clock clock;private final JdbcTemplate jdbc;private final ObjectMapper json;
    public StudentReadModels(JpaStore db,AuthService auth,CardService cards,EligibilityService eligibility,Clock clock,JdbcTemplate jdbc,ObjectMapper json){this.db=db;this.auth=auth;this.cards=cards;this.eligibility=eligibility;this.clock=clock;this.jdbc=jdbc;this.json=json;}
    private void user(Actor actor){auth.live(actor);if(!"USER".equals(actor.principalType()))throw new DomainError("FORBIDDEN",403);}
    @GetMapping("/workspace") public Workspace workspace(@AuthenticationPrincipal Actor a){
        user(a);String own="where r.studentId=:s";Map<String,Object> params=Map.of("s",a.studentId());long borrowed=db.count(BorrowRecord.class,own+" and r.returnedAt is null",params);
        long pending=db.count(BorrowRequest.class,own+" and r.status='PENDING'",params),approved=db.count(BorrowRequest.class,own+" and r.status='APPROVED'",params);
        long overdue=db.count(BorrowRecord.class,own+" and r.returnedAt is null and r.dueAt<:now",Map.of("s",a.studentId(),"now",clock.instant()));
        long unpaid=db.count(Violation.class,"where r.paymentStatus='UNPAID' and r.borrowId in (select b.id from BorrowRecord b where b.studentId=:s)",params);
        BigDecimal fees=jdbc.queryForObject("SELECT COALESCE(SUM(v.compensation_fee),0) FROM violations v JOIN borrow_records b ON b.id=v.borrow_id WHERE b.student_id=? AND v.payment_status='UNPAID'",BigDecimal.class,a.studentId());
        return new Workspace(StudentService.view(db.get(Student.class,a.studentId())),cards.view(db.get(SmartCard.class,a.cardId())),new Dashboard(borrowed,pending,approved,overdue,unpaid,fees,eligibility.check(a.studentId(),null,null,null,null),clock.instant()));
    }
    private static final class Query{
        String where="where 1=1";Map<String,Object> params=new HashMap<>();
        void eq(String field,String value,String key){if(value!=null&&!value.isBlank()){where+=" and "+field+"=:"+key;params.put(key,value);}}
        void search(String expression,String value){if(value!=null&&!value.isBlank()){where+=" and ("+expression+")";params.put("q","%"+value.toLowerCase(Locale.ROOT)+"%");}}
    }
    private <T,R> PageView<R> page(Class<T> type,Query q,Filter filter,Function<T,R> mapper){int p=filter.page()==null?0:filter.page(),s=filter.size()==null?20:filter.size();return new PageView<>(db.list(type,q.where+" order by r.createdAt desc",q.params,p,s).stream().map(mapper).toList(),p,s,db.count(type,q.where,q.params));}
    private String category(Equipment e){return db.get(EquipmentCategory.class,e.categoryId).categoryName;}
    private Query owned(Filter f,Actor a,boolean indirect){Query q=new Query();if(indirect){q.where+=" and r.borrowId in (select b.id from BorrowRecord b where b.studentId=:student)";q.params.put("student",a.studentId());}else q.eq("r.studentId",a.studentId(),"student");return q;}
    private void searchEquipment(Query q,Filter f,boolean indirect){String condition="lower(e.equipmentCode) like :q or lower(e.name) like :q";q.search(indirect?"r.borrowId in (select b.id from BorrowRecord b where b.equipmentId in (select e.id from Equipment e where "+condition+"))":"r.equipmentId in (select e.id from Equipment e where "+condition+")",f.search());}
    @GetMapping("/views/categories") public PageView<EquipmentService.CategoryView> categories(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){user(a);Query q=new Query();q.eq("r.status","ACTIVE","state");q.search("lower(r.categoryName) like :q",f.search());return page(EquipmentCategory.class,q,f,c->new EquipmentService.CategoryView(c.id,c.categoryName,c.description,c.status));}
    @GetMapping("/views/equipment") public PageView<EquipmentRow> equipment(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){user(a);Query q=new Query();q.where+=" and r.status<>'RETIRED'";q.eq("r.status",f.status(),"state");q.eq("r.categoryId",f.categoryId(),"category");q.search("lower(r.equipmentCode) like :q or lower(r.name) like :q or lower(r.description) like :q",f.search());return page(Equipment.class,q,f,e->new EquipmentRow(EquipmentService.view(e),category(e)));}
    private ProofStatus proof(Actor a,String purpose,String target){
        var parameters=Map.of("s",a.sessionId(),"p",purpose,"n",clock.instant(),"target","%\"targetId\":\""+target+"\"%");
        for(AuthChallenge c:db.list(AuthChallenge.class,"where r.sessionId=:s and r.purpose=:p and r.status='VERIFIED' and r.expiresAt>:n and r.transactionContext like :target order by r.createdAt desc",parameters,0,10))try{var context=json.readValue(c.transactionContext,TransactionAuthorizer.Context.class);if(target.equals(context.targetId())&&a.studentId().equals(context.studentId())&&a.cardId().equals(context.cardId()))return new ProofStatus(c.id,c.purpose,target,c.expiresAt);}catch(Exception e){throw new DomainError("CHALLENGE_CONTEXT_INVALID",409);}return null;
    }
    @GetMapping("/views/requests") public PageView<RequestRow> requests(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){user(a);Query q=owned(f,a,false);q.eq("r.status",f.status(),"state");searchEquipment(q,f,false);return page(BorrowRequest.class,q,f,r->{Equipment e=db.get(Equipment.class,r.equipmentId);return new RequestRow(WorkflowViews.request(r),EquipmentService.view(e),category(e),r.requestedAt,proof(a,"BORROW_HANDOVER",r.id));});}
    private BorrowRow borrow(Actor a,BorrowRecord b){Equipment e=db.get(Equipment.class,b.equipmentId);ReturnRequest returned=db.one(ReturnRequest.class,"where r.borrowId=:b order by r.createdAt desc",Map.of("b",b.id)).orElse(null);var violations=db.list(Violation.class,"where r.borrowId=:b order by r.createdAt desc",Map.of("b",b.id),0,10).stream().map(ViolationService::view).toList();return new BorrowRow(WorkflowViews.record(b),EquipmentService.view(e),category(e),returned==null?null:WorkflowViews.returned(returned),returned==null?null:proof(a,"RETURN_CONFIRMATION",returned.id),violations);}
    @GetMapping({"/views/borrows","/views/history"}) public PageView<BorrowRow> borrows(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){user(a);Query q=owned(f,a,false);q.eq("r.status",f.status(),"state");searchEquipment(q,f,false);return page(BorrowRecord.class,q,f,b->borrow(a,b));}
    @GetMapping("/views/returns") public PageView<ReturnRow> returns(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){user(a);Query q=owned(f,a,true);q.eq("r.status",f.status(),"state");searchEquipment(q,f,true);return page(ReturnRequest.class,q,f,r->{BorrowRecord b=db.get(BorrowRecord.class,r.borrowId);Equipment e=db.get(Equipment.class,b.equipmentId);return new ReturnRow(WorkflowViews.returned(r),WorkflowViews.record(b),EquipmentService.view(e),category(e),proof(a,"RETURN_CONFIRMATION",r.id));});}
    @GetMapping("/views/violations") public PageView<ViolationRow> violations(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){user(a);Query q=owned(f,a,true);q.eq("r.paymentStatus",f.status(),"state");searchEquipment(q,f,true);return page(Violation.class,q,f,v->{BorrowRecord b=db.get(BorrowRecord.class,v.borrowId);Equipment e=db.get(Equipment.class,b.equipmentId);return new ViolationRow(ViolationService.view(v),EquipmentService.view(e),category(e),v.createdAt);});}
}

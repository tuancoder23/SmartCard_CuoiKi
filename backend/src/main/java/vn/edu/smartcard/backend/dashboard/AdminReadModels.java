package vn.edu.smartcard.backend.dashboard;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.card.*;
import vn.edu.smartcard.backend.student.*;
import vn.edu.smartcard.backend.equipment.*;
import vn.edu.smartcard.backend.borrowing.*;
import vn.edu.smartcard.backend.returning.*;
import vn.edu.smartcard.backend.violation.*;
import vn.edu.smartcard.backend.audit.*;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.config.Policies;
import java.time.*;
import java.util.*;
import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;

/** Read-only joins and server-side filters needed by administration screens. */
@RestController @RequestMapping("/api/v1/admin") @Transactional
public class AdminReadModels {
    public record Filter(String search,String status,String studentId,String equipmentId,String categoryId,Instant from,Instant to,Integer page,Integer size,Boolean overdue){}
    public record StudentRow(StudentService.View student,List<CardService.CardView> cards){}
    public record CardRow(CardService.CardView card,StudentService.View student,Instant issuedAt){}
    public record BorrowRow(WorkflowViews.RequestView request,StudentService.View student,EquipmentService.View equipment){}
    public record RecordRow(WorkflowViews.RecordView record,StudentService.View student,EquipmentService.View equipment){}
    public record ReturnRow(WorkflowViews.ReturnView returned,RecordRow borrow,long overdueDays,BigDecimal overdueFeeEstimate){}
    public record ViolationRow(ViolationService.View violation,RecordRow borrow,Instant createdAt){}
    public record BorrowDetail(BorrowRow borrow,CardService.CardView card,EligibilityService.Eligibility eligibility,PageView<ViolationService.View> unpaidViolations){}
    public record ProofView(String id,String purpose,String targetId,Instant expiresAt){}
    public record Overview(DashboardService.Dashboard workflow,long activeStudents,long cards,long pendingCards,long lockedCards,long equipment,long maintenance,long unpaidViolations){}
    private final JpaStore db;private final AuthService auth;private final CardService cards;private final DashboardService dashboard;private final ObjectMapper json;private final Clock clock;private final JdbcTemplate jdbc;private final EligibilityService eligibility;private final Policies policies;
    public AdminReadModels(JpaStore db,AuthService auth,CardService cards,DashboardService dashboard,ObjectMapper json,Clock clock,JdbcTemplate jdbc,EligibilityService eligibility,Policies policies){this.db=db;this.auth=auth;this.cards=cards;this.dashboard=dashboard;this.json=json;this.clock=clock;this.jdbc=jdbc;this.eligibility=eligibility;this.policies=policies;}
    private StudentService.View student(String id){return StudentService.view(db.get(Student.class,id));}
    private RecordRow record(BorrowRecord b){return new RecordRow(WorkflowViews.record(b),student(b.studentId),EquipmentService.view(db.get(Equipment.class,b.equipmentId)));}
    private static final class Query {
        String where="where 1=1";Map<String,Object> params=new HashMap<>();
        void eq(String field,String value,String key){if(value!=null && !value.isBlank()){where+=" and "+field+"=:"+key;params.put(key,value);}}
        void search(String expression,String value){if(value!=null && !value.isBlank()){where+=" and ("+expression+")";params.put("q","%"+value.toLowerCase(Locale.ROOT)+"%");}}
        void dates(String field,Filter f){if(f.from()!=null){where+=" and "+field+">=:from";params.put("from",f.from());}if(f.to()!=null){where+=" and "+field+"<=:to";params.put("to",f.to());}}
    }
    private <T,R> PageView<R> page(Class<T> type,Query q,Filter f,java.util.function.Function<T,R> map){int p=f.page()==null?0:f.page(),s=f.size()==null?20:f.size();return new PageView<>(db.list(type,q.where+" order by r.createdAt desc",q.params,p,s).stream().map(map).toList(),p,s,db.count(type,q.where,q.params));}
    @GetMapping("/views/students") public PageView<StudentRow> students(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);Query q=new Query();q.eq("r.status",f.status(),"status");q.eq("r.id",f.studentId(),"student");q.search("lower(r.studentCode) like :q or lower(r.fullName) like :q",f.search());return page(Student.class,q,f,s->new StudentRow(StudentService.view(s),db.list(SmartCard.class,"where r.studentId=:s order by r.createdAt desc",Map.of("s",s.id),0,100).stream().map(cards::view).toList()));}
    @GetMapping("/views/categories") public PageView<EquipmentService.CategoryView> categories(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);Query q=new Query();q.eq("r.status",f.status(),"status");q.search("lower(r.categoryName) like :q",f.search());return page(EquipmentCategory.class,q,f,c->new EquipmentService.CategoryView(c.id,c.categoryName,c.description,c.status));}
    @GetMapping("/views/cards") public PageView<CardRow> cards(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);Query q=new Query();q.eq("r.status",f.status(),"status");q.eq("r.studentId",f.studentId(),"student");q.search("lower(r.cardId) like :q or r.studentId in (select s.id from Student s where lower(s.studentCode) like :q or lower(s.fullName) like :q)",f.search());q.dates("r.createdAt",f);return page(SmartCard.class,q,f,c->new CardRow(cards.view(c),student(c.studentId),c.issuedAt));}
    @GetMapping("/views/equipment") public PageView<EquipmentService.View> equipment(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);Query q=new Query();q.eq("r.status",f.status(),"status");q.eq("r.categoryId",f.categoryId(),"category");q.eq("r.id",f.equipmentId(),"equipment");q.search("lower(r.equipmentCode) like :q or lower(r.name) like :q or lower(r.serialNumber) like :q",f.search());return page(Equipment.class,q,f,EquipmentService::view);}
    private Query workflow(Filter f){Query q=new Query();q.eq("r.status",f.status(),"status");q.eq("r.studentId",f.studentId(),"student");q.eq("r.equipmentId",f.equipmentId(),"equipment");q.search("r.studentId in (select s.id from Student s where lower(s.studentCode) like :q or lower(s.fullName) like :q) or r.equipmentId in (select e.id from Equipment e where lower(e.equipmentCode) like :q or lower(e.name) like :q)",f.search());return q;}
    @GetMapping("/views/borrow-requests") public PageView<BorrowRow> requests(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);Query q=workflow(f);q.dates("r.requestedAt",f);return page(BorrowRequest.class,q,f,r->new BorrowRow(WorkflowViews.request(r),student(r.studentId),EquipmentService.view(db.get(Equipment.class,r.equipmentId))));}
    @GetMapping("/views/borrow-records") public PageView<RecordRow> records(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);Query q=workflow(f);q.dates("r.borrowedAt",f);if(Boolean.TRUE.equals(f.overdue())){q.where+=" and r.returnedAt is null and r.dueAt<:now";q.params.put("now",clock.instant());}return page(BorrowRecord.class,q,f,this::record);}
    @GetMapping("/views/borrow-requests/{id}") public BorrowDetail request(@AuthenticationPrincipal Actor a,@PathVariable String id){
        auth.admin(a);BorrowRequest r=db.get(BorrowRequest.class,id);Equipment e=db.get(Equipment.class,r.equipmentId);SmartCard c=db.get(SmartCard.class,r.cardId);
        var result=eligibility.check(r.studentId,e,r.expectedBorrowAt,r.expectedReturnAt,"APPROVED".equals(r.status)?r.id:null);List<String> reasons=new ArrayList<>(result.reasons());
        if(!"ACTIVE".equals(c.status) || c.expiredAt==null || !clock.instant().isBefore(c.expiredAt))reasons.add("CARD_NOT_ACTIVE");
        if("APPROVED".equals(r.status) && (r.reservationExpiresAt==null || !clock.instant().isBefore(r.reservationExpiresAt)))reasons.add("RESERVATION_EXPIRED");
        var checked=new EligibilityService.Eligibility(reasons.isEmpty(),List.copyOf(reasons),result.currentlyBorrowed(),result.reserved(),result.maximum());
        String where="where r.paymentStatus='UNPAID' and r.borrowId in (select b.id from BorrowRecord b where b.studentId=:s)";var params=Map.of("s",r.studentId);
        var unpaid=new PageView<>(db.list(Violation.class,where+" order by r.createdAt desc",params,0,10).stream().map(ViolationService::view).toList(),0,10,db.count(Violation.class,where,params));
        return new BorrowDetail(new BorrowRow(WorkflowViews.request(r),student(r.studentId),EquipmentService.view(e)),cards.view(c),checked,unpaid);
    }
    @GetMapping("/views/borrow-records/{id}") public RecordRow record(@AuthenticationPrincipal Actor a,@PathVariable String id){auth.admin(a);return record(db.get(BorrowRecord.class,id));}
    private Query related(Filter f){Query q=new Query();q.eq("r.status",f.status(),"status");if(f.studentId()!=null && !f.studentId().isBlank()){q.where+=" and r.borrowId in (select b.id from BorrowRecord b where b.studentId=:student)";q.params.put("student",f.studentId());}if(f.equipmentId()!=null && !f.equipmentId().isBlank()){q.where+=" and r.borrowId in (select b.id from BorrowRecord b where b.equipmentId=:equipment)";q.params.put("equipment",f.equipmentId());}q.search("r.borrowId in (select b.id from BorrowRecord b where b.studentId in (select s.id from Student s where lower(s.studentCode) like :q or lower(s.fullName) like :q) or b.equipmentId in (select e.id from Equipment e where lower(e.equipmentCode) like :q or lower(e.name) like :q))",f.search());q.dates("r.createdAt",f);return q;}
    @GetMapping("/views/return-requests") public PageView<ReturnRow> returns(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);return page(ReturnRequest.class,related(f),f,r->{BorrowRecord b=db.get(BorrowRecord.class,r.borrowId);long days=CompensationCalculator.overdueDays(b.dueAt,b.returnedAt==null?clock.instant():b.returnedAt);BigDecimal estimate="PENDING".equals(r.status)?policies.money("overdue_daily_fee").multiply(BigDecimal.valueOf(days)):null;return new ReturnRow(WorkflowViews.returned(r),record(b),days,estimate);});}
    @GetMapping("/views/violations") public PageView<ViolationRow> violations(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);Query q=related(new Filter(f.search(),null,f.studentId(),f.equipmentId(),f.categoryId(),f.from(),f.to(),f.page(),f.size(),null));q.eq("r.paymentStatus",f.status(),"payment");return page(Violation.class,q,f,r->new ViolationRow(ViolationService.view(r),record(db.get(BorrowRecord.class,r.borrowId)),r.createdAt));}
    @GetMapping("/views/audit-logs") public PageView<DashboardService.AuditView> logs(@AuthenticationPrincipal Actor a,@ModelAttribute Filter f){auth.admin(a);Query q=new Query();q.eq("r.result",f.status(),"status");q.search("lower(r.action) like :q or lower(r.entityType) like :q or lower(r.actorId) like :q",f.search());q.dates("r.createdAt",f);return page(AuditLog.class,q,f,r->new DashboardService.AuditView(r.id,r.actorType,r.actorId,r.action,r.entityType,r.entityId,r.result,r.requestId,r.createdAt));}
    @GetMapping("/transaction-proofs") public List<ProofView> proofs(@AuthenticationPrincipal Actor a,@RequestParam String purpose,@RequestParam String targetId){
        auth.admin(a);DomainError.require(Set.of("BORROW_HANDOVER","RETURN_CONFIRMATION").contains(purpose),"INVALID_PROOF_PURPOSE");
        List<ProofView> result=new ArrayList<>();
        // Apply the target predicate before LIMIT; unrelated newer proofs must
        // never hide a still-valid proof required by a physical handover.
        List<String> ids=jdbc.queryForList("SELECT id FROM auth_challenges WHERE status='VERIFIED' AND purpose=? AND expires_at>? AND JSON_UNQUOTE(JSON_EXTRACT(transaction_context,'$.targetId'))=? ORDER BY created_at DESC LIMIT 100",String.class,purpose,java.sql.Timestamp.from(clock.instant()),targetId);
        for(String id:ids){AuthChallenge c=db.get(AuthChallenge.class,id);
            try{var context=json.readValue(c.transactionContext,TransactionAuthorizer.Context.class);if(targetId.equals(context.targetId()))result.add(new ProofView(c.id,c.purpose,context.targetId(),c.expiresAt));}catch(Exception e){throw new DomainError("INVALID_TRANSACTION_CONTEXT",409);}
        }return result;
    }
    private long count(String sql){return jdbc.queryForObject(sql,Long.class);}
    @GetMapping("/overview") public Overview overview(@AuthenticationPrincipal Actor a){auth.admin(a);return new Overview(dashboard.dashboard(a),count("SELECT COUNT(*) FROM students WHERE status='ACTIVE'"),count("SELECT COUNT(*) FROM smart_cards"),count("SELECT COUNT(*) FROM smart_cards WHERE status='ISSUED_PENDING_VERIFICATION'"),count("SELECT COUNT(*) FROM smart_cards WHERE status='LOCKED'"),count("SELECT COUNT(*) FROM equipment"),count("SELECT COUNT(*) FROM equipment WHERE status='MAINTENANCE'"),count("SELECT COUNT(*) FROM violations WHERE payment_status='UNPAID'"));}
}

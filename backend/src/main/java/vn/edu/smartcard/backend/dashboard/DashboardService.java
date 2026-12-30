package vn.edu.smartcard.backend.dashboard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.audit.*;
import vn.edu.smartcard.backend.config.Policies;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
@Service @Transactional
public class DashboardService {
    public record Dashboard(long students,long activeCards,long available,long reserved,long borrowed,long pendingBorrowRequests,long pendingReturnRequests,long overdue,BigDecimal unpaidCompensation){}
    public record AuditView(String id,String actorType,String actorId,String action,String entityType,String entityId,String result,String requestId,Instant createdAt,String studentId,String equipmentId,String businessRequestId,String beforeState,String afterState,String note){}
    public record Setting(String key,String value,String description){}
    private final JpaStore db;private final AuthService auth;private final JdbcTemplate jdbc;private final AuditService audit;private final Clock clock;
    public DashboardService(JpaStore db,AuthService auth,JdbcTemplate jdbc,AuditService audit,Clock clock){this.db=db;this.auth=auth;this.jdbc=jdbc;this.audit=audit;this.clock=clock;}
    private long count(String sql,Object... args){return jdbc.queryForObject(sql,Long.class,args);}
    public Dashboard dashboard(Actor actor){auth.admin(actor);return new Dashboard(count("SELECT COUNT(*) FROM students"),count("SELECT COUNT(*) FROM smart_cards WHERE status='ACTIVE'"),count("SELECT COUNT(*) FROM equipment WHERE status='AVAILABLE'"),count("SELECT COUNT(*) FROM equipment WHERE status='RESERVED'"),count("SELECT COUNT(*) FROM equipment WHERE status='BORROWED'"),count("SELECT COUNT(*) FROM borrow_requests WHERE status='PENDING'"),count("SELECT COUNT(*) FROM return_requests WHERE status='PENDING'"),count("SELECT COUNT(*) FROM borrow_records WHERE returned_at IS NULL AND due_at<?",java.sql.Timestamp.from(clock.instant())),jdbc.queryForObject("SELECT COALESCE(SUM(compensation_fee),0) FROM violations WHERE payment_status='UNPAID'",BigDecimal.class));}
    public PageView<AuditView> logs(Actor actor,int page,int size){auth.admin(actor);return new PageView<>(db.list(AuditLog.class,"order by r.createdAt desc",Map.of(),page,size).stream().map(r->view(r)).toList(),page,size,db.count(AuditLog.class,"",Map.of()));}
    public static AuditView view(AuditLog r){return new AuditView(r.id,r.actorType,r.actorId,r.action,r.entityType,r.entityId,r.result,r.requestId,r.createdAt,r.studentId,r.equipmentId,r.businessRequestId,r.beforeState,r.afterState,r.note);}
    public List<Setting> settings(Actor actor){auth.admin(actor);return jdbc.query("SELECT setting_key,setting_value,description FROM system_settings ORDER BY setting_key",(rs,n)->new Setting(rs.getString(1),rs.getString(2),rs.getString(3)));}
    public void setting(Actor actor,String key,String value){
        auth.admin(actor);var ranges=Map.ofEntries(Map.entry("max_borrowed",100),Map.entry("max_borrow_days",365),Map.entry("reservation_minutes",1440),Map.entry("challenge_seconds",600),Map.entry("session_minutes",10080),Map.entry("issuance_minutes",1440),Map.entry("card_valid_days",3650),Map.entry("login_attempts",100),Map.entry("login_window_minutes",60));
        if(ranges.containsKey(key)){int n=Integer.parseInt(value);DomainError.require(n>=1 && n<=ranges.get(key),"INVALID_POLICY_VALUE");}
        else if(Set.of("overdue_daily_fee","loss_multiplier").contains(key)){BigDecimal n=new BigDecimal(value);DomainError.require(n.signum()>=0 && n.scale()<=2 && n.compareTo(new BigDecimal("1000000"))<=0,"INVALID_POLICY_VALUE");}
        else throw DomainError.missing();
        jdbc.update("UPDATE system_settings SET setting_value=?,updated_at=? WHERE setting_key=?",value,java.sql.Timestamp.from(clock.instant()),key);audit.event(actor,"POLICY_UPDATED","SystemSetting",UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
    }
}

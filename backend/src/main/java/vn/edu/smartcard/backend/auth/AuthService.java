package vn.edu.smartcard.backend.auth;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.config.Policies;
import vn.edu.smartcard.backend.card.SmartCard;
import vn.edu.smartcard.backend.student.Student;
import vn.edu.smartcard.backend.audit.AuditService;
import java.time.*;
import java.sql.Timestamp;
import java.security.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

@Service
public class AuthService {
    private final JpaStore db;private final JdbcTemplate jdbc;private final PasswordEncoder passwords;private final Clock clock;private final Policies policies;private final AuditService audit;private final TransactionTemplate transactions;
    private final SecureRandom random=new SecureRandom();
    @Value("${app.admin-username:}") private String initialUsername;
    @Value("${app.admin-initial-password:}") private String initialPassword;
    private final String dummyHash;
    public record SessionView(String token,String role,String principalId,String cardId,Instant expiresAt){}
    public AuthService(JpaStore db,JdbcTemplate jdbc,PasswordEncoder passwords,Clock clock,Policies policies,AuditService audit,org.springframework.transaction.PlatformTransactionManager manager){
        this.db=db;this.jdbc=jdbc;this.passwords=passwords;this.clock=clock;this.policies=policies;this.audit=audit;this.transactions=new TransactionTemplate(manager);dummyHash=passwords.encode(UUID.randomUUID().toString());
    }
    @Transactional public void bootstrap(){
        if(db.count(AdminUser.class,"",Map.of())>0)return;
        if(initialUsername.isBlank() && initialPassword.isBlank())return;
        if(!initialUsername.matches("[A-Za-z0-9._-]{3,80}") || initialPassword.length()<12 || initialPassword.getBytes(StandardCharsets.UTF_8).length>72)throw new IllegalStateException("Invalid admin bootstrap configuration");
        AdminUser admin=new AdminUser();admin.username=initialUsername.toLowerCase(Locale.ROOT);admin.passwordHash=passwords.encode(initialPassword);admin.fullName="System administrator";admin.status="ACTIVE";db.add(admin);audit.event(null,"ADMIN_BOOTSTRAPPED","AdminUser",admin.id);
    }
    public SessionView login(String username,String password){
        String normalized=username.trim().toLowerCase(Locale.ROOT);
        SessionView result=transactions.execute(tx -> {
            String bucket=hash(normalized.getBytes(StandardCharsets.UTF_8));Instant now=clock.instant();
            jdbc.update("INSERT INTO auth_login_limits(bucket_key,attempts,window_start) VALUES (?,0,?) ON DUPLICATE KEY UPDATE bucket_key=VALUES(bucket_key)",bucket,Timestamp.from(now));
            record Limit(int attempts,Instant start){}
            Limit limit=jdbc.queryForObject("SELECT attempts,window_start FROM auth_login_limits WHERE bucket_key=? FOR UPDATE",(rs,n)->new Limit(rs.getInt("attempts"),rs.getTimestamp("window_start").toInstant()),bucket);
            Instant start=limit.start();int attempts=limit.attempts();
            if(!now.isBefore(start.plusSeconds(policies.number("login_window_minutes")*60L))){attempts=0;start=now;}
            if(attempts>=policies.number("login_attempts"))throw new DomainError("LOGIN_RATE_LIMITED",429);
            AdminUser admin=db.one(AdminUser.class,"where r.username=:u",Map.of("u",normalized)).orElse(null);
            boolean valid=password.getBytes(StandardCharsets.UTF_8).length<=72 && passwords.matches(password,admin==null?dummyHash:admin.passwordHash);
            if(admin==null || !valid || !"ACTIVE".equals(admin.status)){
                jdbc.update("UPDATE auth_login_limits SET attempts=?,window_start=? WHERE bucket_key=?",attempts+1,Timestamp.from(start),bucket);
                audit.failure(null,"ADMIN_LOGIN_REJECTED","LoginAttempt","00000000-0000-0000-0000-000000000000");return null;
            }
            jdbc.update("UPDATE auth_login_limits SET attempts=0,window_start=? WHERE bucket_key=?",Timestamp.from(now),bucket);
            SessionView view=issue("ADMIN",admin.id,null);audit.event(new Actor(null,"ADMIN",admin.id,null,null),"ADMIN_LOGIN","AdminUser",admin.id);return view;
        });
        if(result==null)throw new DomainError("INVALID_CREDENTIALS",401);return result;
    }
    public SessionView issue(String type,String principalId,String cardId){
        byte[] token=new byte[32];random.nextBytes(token);String raw=Base64.getUrlEncoder().withoutPadding().encodeToString(token);
        AuthSession session=new AuthSession();session.principalType=type;session.principalId=principalId;session.cardId=cardId;session.tokenHash=hash(raw.getBytes(StandardCharsets.US_ASCII));session.expiresAt=clock.instant().plusSeconds(policies.number("session_minutes")*60L);db.add(session);
        return new SessionView(raw,"ROLE_"+type,principalId,cardId,session.expiresAt);
    }
    @Transactional(readOnly=true) public Actor resolve(String token){
        if(!token.matches("[A-Za-z0-9_-]{43}"))throw new DomainError("SESSION_INVALID",401);
        AuthSession session=db.one(AuthSession.class,"where r.tokenHash=:h",Map.of("h",hash(token.getBytes(StandardCharsets.US_ASCII)))).orElseThrow(() -> new DomainError("SESSION_INVALID",401));
        return validate(session,false);
    }
    public Actor live(Actor actor){
        AuthSession hint=db.get(AuthSession.class,actor.sessionId());
        if(hint.cardId!=null)db.lock(SmartCard.class,hint.cardId);
        Actor verified=validate(db.lock(AuthSession.class,actor.sessionId()),true);
        if(!verified.equals(actor))throw new DomainError("SESSION_INVALID",401);
        return verified;
    }
    public Actor admin(Actor actor){Actor verified=live(actor);if(!verified.admin())throw new DomainError("FORBIDDEN",403);return verified;}
    private Actor validate(AuthSession session,boolean lock){
        Instant now=clock.instant();if(session.revokedAt!=null || !now.isBefore(session.expiresAt))throw new DomainError("SESSION_INVALID",401);
        if("ADMIN".equals(session.principalType)){
            if(!"ACTIVE".equals(db.get(AdminUser.class,session.principalId).status))throw new DomainError("SESSION_INVALID",401);
            return new Actor(session.id,"ADMIN",session.principalId,null,null);
        }
        SmartCard card=db.get(SmartCard.class,session.cardId);Student student=lock?db.lock(Student.class,card.studentId):db.get(Student.class,card.studentId);
        if(!"ACTIVE".equals(card.status) || card.expiredAt==null || !now.isBefore(card.expiredAt) || !"ACTIVE".equals(student.status) || !student.id.equals(session.principalId))throw new DomainError("SESSION_INVALID",401);
        return new Actor(session.id,"USER",student.id,card.id,student.id);
    }
    @Transactional public void logout(Actor actor){db.lock(AuthSession.class,actor.sessionId()).revokedAt=clock.instant();audit.event(actor,"LOGOUT","AuthSession",actor.sessionId());}
    public static String hash(byte[] bytes){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}

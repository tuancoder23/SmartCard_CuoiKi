package vn.edu.smartcard.backend.card;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.student.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.config.Policies;
import vn.edu.smartcard.backend.audit.AuditService;
import java.time.*;
import java.util.*;
import java.io.ByteArrayOutputStream;
import java.nio.charset.*;
@Service @Transactional
public class CardService {
    public record CardView(String id,String cardId,String studentId,String status,String publicKeyFingerprint,String appletAid,long syncedProfileVersion,boolean profileSyncRequired,Instant expiredAt){}
    public record IssuanceView(String id,String status,Instant expiresAt,CardView card,StudentService.View student,String profileTlvBase64,String originalPhotoUrl){}
    private final JpaStore db;private final AuthService auth;private final CardSequenceService sequences;private final Clock clock;private final Policies policies;private final AuditService audit;private final JdbcTemplate jdbc;
    public CardService(JpaStore db,AuthService auth,CardSequenceService sequences,Clock clock,Policies policies,AuditService audit,JdbcTemplate jdbc){this.db=db;this.auth=auth;this.sequences=sequences;this.clock=clock;this.policies=policies;this.audit=audit;this.jdbc=jdbc;}
    public CardView view(SmartCard c){return new CardView(c.id,c.cardId,c.studentId,c.status,c.publicKeyFingerprint,c.appletAid,c.syncedProfileVersion,c.syncedProfileVersion<db.get(Student.class,c.studentId).profileVersion,c.expiredAt);}
    public IssuanceView start(Actor actor,String studentId){
        auth.admin(actor);Student student=db.lock(Student.class,studentId);DomainError.require("ACTIVE".equals(student.status),"STUDENT_NOT_ACTIVE");DomainError.require(student.photo!=null,"STUDENT_PHOTO_REQUIRED");profile(student);
        for(var old:db.list(SmartCard.class,"where r.studentId=:s and r.status in ('ACTIVE','LOCKED','ISSUED_PENDING_VERIFICATION')",Map.of("s",studentId),0,100))if(old.expiredAt!=null && !clock.instant().isBefore(old.expiredAt)){old.status="EXPIRED";invalidate(old.id);}
        DomainError.require(db.count(SmartCard.class,"where r.studentId=:s and r.status in ('ISSUING','ISSUED_PENDING_VERIFICATION','ACTIVE','LOCKED')",Map.of("s",studentId))==0,"STUDENT_ALREADY_HAS_LIVE_CARD");
        SmartCard card=new SmartCard();card.cardId=sequences.next();card.studentId=student.id;card.keyAlgorithm="RSA-2048-SHA256";card.appletAid="F045515549500101";card.status="ISSUING";db.add(card);
        IssuanceSession session=new IssuanceSession();session.cardId=card.id;session.studentId=student.id;session.initiatedBy=actor.principalId();session.status="ISSUING";session.expiresAt=clock.instant().plusSeconds(policies.number("issuance_minutes")*60L);session.profileVersion=student.profileVersion;session.profileTlv=profile(student);session.photo=student.photo.clone();session.photoContentType=student.photoContentType;db.add(session);db.flush();audit.event(actor,"ISSUANCE_STARTED","IssuanceSession",session.id);return issuance(session);
    }
    private IssuanceView issuance(IssuanceSession r){Student student=db.get(Student.class,r.studentId);DomainError.require(r.profileTlv!=null,"ISSUANCE_SNAPSHOT_UNAVAILABLE");return new IssuanceView(r.id,r.status,r.expiresAt,view(db.get(SmartCard.class,r.cardId)),StudentService.view(student),Base64.getEncoder().encodeToString(r.profileTlv),"/api/v1/admin/cards/issuances/"+r.id+"/photo");}
    public IssuanceSession photo(Actor actor,String id){auth.admin(actor);return db.get(IssuanceSession.class,id);}
    public IssuanceView get(Actor actor,String id){auth.admin(actor);return issuance(db.get(IssuanceSession.class,id));}
    public CardView complete(Actor actor,String id,String keyBase64){
        auth.admin(actor);IssuanceSession hint=db.get(IssuanceSession.class,id);SmartCard card=db.lock(SmartCard.class,hint.cardId);IssuanceSession session=db.lock(IssuanceSession.class,id);
        if(!session.initiatedBy.equals(actor.principalId()))throw new DomainError("ISSUANCE_OPERATOR_MISMATCH",403);
        byte[] der=CardSignatures.publicKey(CardSignatures.decode(keyBase64)).getEncoded();String fingerprint=AuthService.hash(der);
        if("COMPLETED".equals(session.status)){DomainError.require(fingerprint.equals(card.publicKeyFingerprint),"PUBLIC_KEY_IMMUTABLE");return view(card);}
        DomainError.require("ISSUING".equals(session.status) && "ISSUING".equals(card.status),"ISSUANCE_NOT_OPEN");DomainError.require(clock.instant().isBefore(session.expiresAt),"ISSUANCE_EXPIRED");
        DomainError.require(card.publicKey==null,"PUBLIC_KEY_IMMUTABLE");card.publicKey=der;card.publicKeyFingerprint=fingerprint;card.status="ISSUED_PENDING_VERIFICATION";card.issuedAt=clock.instant();card.expiredAt=clock.instant().plusSeconds(policies.number("card_valid_days")*86400L);card.syncedProfileVersion=session.profileVersion;
        session.status="COMPLETED";session.completedAt=clock.instant();db.flush();audit.event(actor,"ISSUANCE_COMPLETED_PENDING_PROOF","SmartCard",card.id);return view(card);
    }
    public CardView fail(Actor actor,String id,String reason){auth.admin(actor);IssuanceSession hint=db.get(IssuanceSession.class,id);SmartCard card=db.lock(SmartCard.class,hint.cardId);IssuanceSession session=db.lock(IssuanceSession.class,id);if(!session.initiatedBy.equals(actor.principalId()))throw new DomainError("ISSUANCE_OPERATOR_MISMATCH",403);DomainError.require("ISSUING".equals(session.status),"ISSUANCE_NOT_OPEN");session.status="FAILED";session.failureReason=reason;card.status="ISSUE_FAILED";audit.event(actor,"ISSUANCE_FAILED","SmartCard",card.id);return view(card);}
    public CardView lifecycle(Actor actor,String id,String target,String reason){
        auth.admin(actor);SmartCard card=db.lock(SmartCard.class,id);DomainError.require(!"REVOKED".equals(card.status),"CARD_REVOKED_TERMINAL");
        if(target.equals("ACTIVE")){DomainError.require("LOCKED".equals(card.status),"INVALID_CARD_TRANSITION");DomainError.require(card.expiredAt!=null && clock.instant().isBefore(card.expiredAt),"CARD_EXPIRED");}
        else if(target.equals("LOCKED")){DomainError.require(Set.of("ACTIVE","ISSUED_PENDING_VERIFICATION").contains(card.status),"INVALID_CARD_TRANSITION");card.blockedAt=clock.instant();card.blockedReason=reason;}
        else if(target.equals("REVOKED"))card.revokedAt=clock.instant();else throw new DomainError("INVALID_CARD_TRANSITION",400);
        // A card pending first proof must not be promoted by an administrative unlock.
        if(target.equals("ACTIVE") && card.activatedAt==null)target="ISSUED_PENDING_VERIFICATION";
        card.status=target;invalidate(id);audit.event(actor,"CARD_"+target,"SmartCard",id);return view(card);
    }
    public void invalidate(String cardId){jdbc.update("UPDATE auth_sessions SET revoked_at=? WHERE card_id=? AND revoked_at IS NULL",java.sql.Timestamp.from(clock.instant()),cardId);jdbc.update("UPDATE auth_challenges SET status='CANCELLED' WHERE card_id=? AND status IN ('NEW','VERIFIED')",cardId);}
    public PageView<CardView> list(Actor actor,String studentId,int page,int size){auth.admin(actor);String where=studentId==null?"":"where r.studentId=:s";Map<String,?> p=studentId==null?Map.of():Map.of("s",studentId);return new PageView<>(db.list(SmartCard.class,where+" order by r.createdAt desc",p,page,size).stream().map(this::view).toList(),page,size,db.count(SmartCard.class,where,p));}
    public CardView synced(Actor actor,String id,long version){auth.admin(actor);SmartCard card=db.lock(SmartCard.class,id);DomainError.require("ACTIVE".equals(card.status),"CARD_NOT_ACTIVE");DomainError.require(version==db.get(Student.class,card.studentId).profileVersion && version>=card.syncedProfileVersion,"INVALID_PROFILE_VERSION");card.syncedProfileVersion=version;audit.event(actor,"TRUSTED_HOST_PROFILE_SYNC_ACK","SmartCard",id);return view(card);}
    public static byte[] profile(Student s){
        String[] values={s.studentCode,s.fullName,s.dateOfBirth.toString(),s.gender,s.className,s.faculty,s.email,s.phoneNumber};int[] max={20,80,10,1,24,48,64,16};var out=new ByteArrayOutputStream();
        try {for(int i=0;i<values.length;i++){var bytes=StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT).encode(java.nio.CharBuffer.wrap(values[i]));byte[] data=new byte[bytes.remaining()];bytes.get(data);DomainError.require(data.length>0 && data.length<=max[i],"CARD_PROFILE_FIELD_TOO_LONG");out.write(i+1);out.write(data.length>>>8);out.write(data.length);out.writeBytes(data);}return out.toByteArray();}catch(CharacterCodingException e){throw new DomainError("INVALID_UTF8",400);}
    }
}

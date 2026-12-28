package vn.edu.smartcard.backend.auth;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.card.*;
import vn.edu.smartcard.backend.student.Student;
import vn.edu.smartcard.backend.config.Policies;
import vn.edu.smartcard.backend.audit.AuditService;
import java.time.*;
import java.util.*;
import java.security.SecureRandom;
@Service @Transactional
public class CardLoginService {
    public record ChallengeView(String challengeId,String purpose,String nonce,String apduData,String signedPayload,Instant expiresAt,String transactionId,String equipmentId){}
    private final JpaStore db;private final AuthService auth;private final Clock clock;private final Policies policies;private final AuditService audit;private final SecureRandom random=new SecureRandom();
    public CardLoginService(JpaStore db,AuthService auth,Clock clock,Policies policies,AuditService audit){this.db=db;this.auth=auth;this.clock=clock;this.policies=policies;this.audit=audit;}
    public ChallengeView challenge(String cardId){
        SmartCard found=db.one(SmartCard.class,"where r.cardId=:c",Map.of("c",cardId)).orElseThrow(DomainError::missing);SmartCard card=db.lock(SmartCard.class,found.id);allowed(card);
        AuthChallenge c=new AuthChallenge();c.cardId=card.id;c.purpose="LOGIN";c.challenge=new byte[32];random.nextBytes(c.challenge);c.payloadHash=AuthService.hash(CardSignatures.login(card.cardId,c.challenge));c.status="NEW";c.expiresAt=clock.instant().plusSeconds(policies.number("challenge_seconds"));db.add(c);
        return new ChallengeView(c.id,c.purpose,b64(c.challenge),b64(c.challenge),b64(CardSignatures.login(card.cardId,c.challenge)),c.expiresAt,null,null);
    }
    public AuthService.SessionView verify(String challengeId,String signature){
        AuthChallenge hint=db.get(AuthChallenge.class,challengeId);SmartCard card=db.lock(SmartCard.class,hint.cardId);AuthChallenge c=db.lock(AuthChallenge.class,challengeId);allowed(card);
        DomainError.require(c.purpose.equals("LOGIN"),"CHALLENGE_PURPOSE_MISMATCH");DomainError.require(c.status.equals("NEW"),"CHALLENGE_ALREADY_USED");DomainError.require(clock.instant().isBefore(c.expiresAt),"CHALLENGE_EXPIRED");
        CardSignatures.verify(card.publicKey,CardSignatures.login(card.cardId,c.challenge),CardSignatures.decode(signature));
        c.status="CONSUMED";c.consumedAt=clock.instant();card.status="ACTIVE";if(card.activatedAt==null)card.activatedAt=clock.instant();
        var session=auth.issue("USER",card.studentId,card.id);audit.event(new Actor(null,"USER",card.studentId,card.id,card.studentId),"CARD_LOGIN","SmartCard",card.id);return session;
    }
    private void allowed(SmartCard card){
        DomainError.require(Set.of("ACTIVE","ISSUED_PENDING_VERIFICATION").contains(card.status),"CARD_NOT_ACTIVE");DomainError.require(card.expiredAt!=null && clock.instant().isBefore(card.expiredAt),"CARD_EXPIRED");DomainError.require(card.publicKey!=null,"CARD_KEY_NOT_REGISTERED");
        DomainError.require("ACTIVE".equals(db.get(Student.class,card.studentId).status),"STUDENT_NOT_ACTIVE");
    }
    static String b64(byte[] b){return Base64.getEncoder().encodeToString(b);}
}

package vn.edu.smartcard.backend.config;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.smartcard.backend.common.JpaStore;
import vn.edu.smartcard.backend.borrowing.BorrowRequest;
import vn.edu.smartcard.backend.equipment.Equipment;
import vn.edu.smartcard.backend.card.*;
import vn.edu.smartcard.backend.audit.AuditService;
import java.time.*;
import java.util.Map;
@Service
public class WorkflowMaintenance {
    private final JpaStore db;private final Clock clock;private final CardService cards;private final AuditService audit;
    public WorkflowMaintenance(JpaStore db,Clock clock,CardService cards,AuditService audit){this.db=db;this.clock=clock;this.cards=cards;this.audit=audit;}
    @Transactional public void expire(){
        Instant now=clock.instant();
        for(var hint:db.list(BorrowRequest.class,"where r.status='APPROVED' and r.reservationExpiresAt<=:n order by r.id",Map.of("n",now),0,100)){
            BorrowRequest r=db.lock(BorrowRequest.class,hint.id);if(!r.status.equals("APPROVED") || r.reservationExpiresAt.isAfter(now))continue;
            Equipment e=db.lock(Equipment.class,r.equipmentId);if(e.status.equals("RESERVED"))e.status="AVAILABLE";r.status="EXPIRED";audit.event(null,"RESERVATION_EXPIRED","BorrowRequest",r.id);
        }
        for(var hint:db.list(SmartCard.class,"where r.status in ('ACTIVE','LOCKED','ISSUED_PENDING_VERIFICATION') and r.expiredAt<=:n order by r.id",Map.of("n",now),0,100)){
            SmartCard card=db.lock(SmartCard.class,hint.id);if(card.status.equals("REVOKED") || card.expiredAt.isAfter(now))continue;card.status="EXPIRED";cards.invalidate(card.id);audit.event(null,"CARD_EXPIRED","SmartCard",card.id);
        }
        for(var hint:db.list(IssuanceSession.class,"where r.status='ISSUING' and r.expiresAt<=:n order by r.cardId",Map.of("n",now),0,100)){
            SmartCard card=db.lock(SmartCard.class,hint.cardId);IssuanceSession s=db.lock(IssuanceSession.class,hint.id);if(!s.status.equals("ISSUING"))continue;s.status="EXPIRED";s.failureReason="ISSUANCE_TTL_EXCEEDED";card.status="ISSUE_FAILED";audit.event(null,"ISSUANCE_EXPIRED","IssuanceSession",s.id);
        }
    }
}

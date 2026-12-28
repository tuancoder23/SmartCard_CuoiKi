package vn.edu.smartcard.backend.borrowing;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="borrow_requests")
public class BorrowRequest extends BaseRow {
    @Column(length=36,nullable=false)
    public String studentId;
    @Column(length=36,nullable=false)
    public String cardId;
    @Column(length=36,nullable=false)
    public String equipmentId;
    @Column(length=36,nullable=false)
    public String authorizationChallengeId;
    @Column(length=1000,nullable=false)
    public String reason;
    @Column(nullable=false)
    public Instant expectedBorrowAt;
    @Column(nullable=false)
    public Instant expectedReturnAt;
    @Column(nullable=false)
    public Instant requestedAt;
    @Column(length=40,nullable=false)
    public String status;
    @Column(length=36)
    public String approvedBy;
    public Instant approvedAt;
    @Column(length=500)
    public String rejectionReason;
    public Instant reservationExpiresAt;
}

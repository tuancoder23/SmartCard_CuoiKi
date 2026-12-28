package vn.edu.smartcard.backend.returning;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="return_requests")
public class ReturnRequest extends BaseRow {
    @Column(length=36,nullable=false)
    public String borrowId;
    @Column(length=36)
    public String authorizationChallengeId;
    @Column(nullable=false)
    public Instant requestedAt;
    @Column(length=40,nullable=false)
    public String status;
    @Column(length=40)
    public String inspectedCondition;
    @Column(length=36)
    public String inspectedBy;
    public Instant inspectedAt;
    @Column(length=1000)
    public String note;
    @Column(nullable=false)
    public boolean exceptional;
    @Column(length=1000)
    public String exceptionReason;
    @Column(length=36)
    public String confirmationAuthorizationId;
}

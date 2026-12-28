package vn.edu.smartcard.backend.card;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="card_issuance_sessions")
public class IssuanceSession extends BaseRow {
    @Column(length=36,nullable=false)
    public String cardId;
    @Column(length=36,nullable=false)
    public String studentId;
    @Column(length=36,nullable=false)
    public String initiatedBy;
    @Column(length=40,nullable=false)
    public String status;
    @Column(nullable=false)
    public Instant expiresAt;
    public Instant completedAt;
    @Column(length=500)
    public String failureReason;
    @Column(nullable=false)
    public long profileVersion;
    @Lob @Column(columnDefinition="longblob") public byte[] profileTlv;
    @Lob @Column(columnDefinition="longblob") public byte[] photo;
    @Column(length=80) public String photoContentType;
}

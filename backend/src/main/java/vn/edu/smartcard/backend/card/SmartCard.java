package vn.edu.smartcard.backend.card;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="smart_cards")
public class SmartCard extends BaseRow {
    @Column(length=18,nullable=false)
    public String cardId;
    @Column(length=36,nullable=false)
    public String studentId;
    @Lob @Column(columnDefinition="longblob")
    public byte[] publicKey;
    @Column(length=64)
    public String publicKeyFingerprint;
    @Column(length=40,nullable=false)
    public String keyAlgorithm;
    @Column(length=32,nullable=false)
    public String appletAid;
    @Column(length=40,nullable=false)
    public String status;
    @Column(nullable=false)
    public long syncedProfileVersion;
    public Instant issuedAt;
    public Instant activatedAt;
    public Instant expiredAt;
    public Instant blockedAt;
    @Column(length=500)
    public String blockedReason;
    public Instant revokedAt;
}

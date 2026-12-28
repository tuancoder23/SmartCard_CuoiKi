package vn.edu.smartcard.backend.auth;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="auth_challenges")
public class AuthChallenge extends BaseRow {
    @Column(length=36,nullable=false)
    public String cardId;
    @Column(length=36)
    public String sessionId;
    @Lob
    @Column(nullable=false,columnDefinition="longblob")
    public byte[] challenge;
    @Column(length=40,nullable=false)
    public String purpose;
    @Column(length=6000)
    public String transactionContext;
    @Column(length=64,nullable=false)
    public String payloadHash;
    @Column(length=40,nullable=false)
    public String status;
    @Column(nullable=false)
    public Instant expiresAt;
    public Instant consumedAt;
    @Lob @Column(columnDefinition="longblob")
    public byte[] signature;
    @Column(length=36)
    public String resultId;
}

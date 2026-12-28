package vn.edu.smartcard.backend.auth;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="auth_sessions")
public class AuthSession extends BaseRow {
    @Column(length=20,nullable=false)
    public String principalType;
    @Column(length=36,nullable=false)
    public String principalId;
    @Column(length=36)
    public String cardId;
    @Column(length=64,nullable=false)
    public String tokenHash;
    @Column(nullable=false)
    public Instant expiresAt;
    public Instant revokedAt;
}

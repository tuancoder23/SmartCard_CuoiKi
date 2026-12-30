package vn.edu.smartcard.backend.agent;
import jakarta.persistence.*;
import java.time.Instant;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="card_agents")
public class CardAgent extends BaseRow {
    @Column(nullable=false,length=36) public String adminSessionId;
    @Column(nullable=false,length=64) public String pairHash;
    @Column(length=64) public String tokenHash;
    @Column(nullable=false) public Instant expiresAt;
    public Instant pairedAt,lastSeenAt;
    @Column(length=6000) public String readersJson;
    @Column(length=36) public String deviceId,registeredBy,revokedBy;
    @Column(length=100) public String agentName;
    @Column(length=200) public String devicePublicKey;
    public Instant registeredAt,credentialExpiresAt,revokedAt,challengeExpiresAt,challengeWindow;
    @Column(length=43) public String challengeNonce;
    @Column(nullable=false) public int challengeCount;
    @Column(length=250) public String inspectedReader;
    @Column(length=16) public String inspectedStatus;
    public Instant inspectedAt;
}

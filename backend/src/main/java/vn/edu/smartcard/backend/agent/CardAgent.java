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
}

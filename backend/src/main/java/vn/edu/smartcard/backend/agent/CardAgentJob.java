package vn.edu.smartcard.backend.agent;
import jakarta.persistence.*;
import java.time.Instant;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="card_agent_jobs")
public class CardAgentJob extends BaseRow {
    @Column(nullable=false,length=36) public String adminSessionId;
    @Column(nullable=false,length=36) public String agentId,requestId;
    @Column(nullable=false,length=32) public String operation,status;
    @Column(length=36) public String targetId;
    @Column(nullable=false,length=250) public String reader;
    @Column(nullable=false,length=60) public String stage;
    @Column(nullable=false) public Instant expiresAt;
    @Column(length=64) public String nonceHash,fingerprint;
    @Column(length=18) public String cardLabel;
    @Column(length=1500) public String publicKey;
    @Column(length=6000) public String resultJson;
}

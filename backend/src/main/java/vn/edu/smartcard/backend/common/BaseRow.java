package vn.edu.smartcard.backend.common;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@MappedSuperclass
public abstract class BaseRow {
    @Id @Column(length=36) public String id=UUID.randomUUID().toString();
    @Version public long rowVersion;
    @Column(nullable=false) public Instant createdAt=Instant.now();
    @Column(nullable=false) public Instant updatedAt=Instant.now();
    @PreUpdate void updated() {updatedAt=Instant.now();}
}

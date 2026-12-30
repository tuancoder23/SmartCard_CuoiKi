package vn.edu.smartcard.backend.audit;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="audit_logs")
public class AuditLog extends BaseRow {
    @Column(length=20,nullable=false)
    public String actorType;
    @Column(length=36,nullable=false)
    public String actorId;
    @Column(length=100,nullable=false)
    public String action;
    @Column(length=80,nullable=false)
    public String entityType;
    @Column(length=36,nullable=false)
    public String entityId;
    @Column(length=40,nullable=false)
    public String result;
    @Column(length=36,nullable=false)
    public String requestId;
    @Column(length=36) public String studentId,equipmentId,businessRequestId;
    @Column(length=500) public String beforeState,afterState;
    @Column(length=1000) public String note;
}

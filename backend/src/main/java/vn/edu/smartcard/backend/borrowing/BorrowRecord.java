package vn.edu.smartcard.backend.borrowing;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="borrow_records")
public class BorrowRecord extends BaseRow {
    @Column(length=36,nullable=false)
    public String requestId;
    @Column(length=36,nullable=false)
    public String studentId;
    @Column(length=36,nullable=false)
    public String equipmentId;
    @Column(length=36,nullable=false)
    public String handoverAuthorizationId;
    @Column(nullable=false)
    public Instant borrowedAt;
    @Column(nullable=false)
    public Instant dueAt;
    public Instant returnedAt;
    @Column(length=40,nullable=false)
    public String conditionBefore;
    @Column(length=40)
    public String conditionAfter;
    @Column(length=40,nullable=false)
    public String status;
    @Column(length=36,nullable=false)
    public String deliveredBy;
    @Column(length=36)
    public String receivedBy;
}

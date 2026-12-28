package vn.edu.smartcard.backend.violation;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="violations")
public class Violation extends BaseRow {
    @Column(length=36,nullable=false)
    public String borrowId;
    @Column(length=40,nullable=false)
    public String violationType;
    @Column(length=1000,nullable=false)
    public String description;
    @Column(nullable=false)
    public long overdueDays;
    @Column(nullable=false,precision=14,scale=2)
    public BigDecimal compensationFee;
    @Column(nullable=false,precision=14,scale=2)
    public BigDecimal appliedRate;
    @Column(length=40,nullable=false)
    public String paymentStatus;
    @Column(length=36,nullable=false)
    public String createdBy;
    public Instant paidAt;
}

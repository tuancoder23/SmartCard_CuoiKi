package vn.edu.smartcard.backend.equipment;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="equipment")
public class Equipment extends BaseRow {
    @Column(length=60,nullable=false)
    public String equipmentCode;
    @Column(length=36,nullable=false)
    public String categoryId;
    @Column(length=160,nullable=false)
    public String name;
    @Column(length=2000)
    public String description;
    @Column(length=120,nullable=false)
    public String serialNumber;
    @Column(nullable=false,precision=14,scale=2)
    public BigDecimal replacementValue;
    @Column(length=40,nullable=false)
    public String physicalCondition;
    @Column(length=40,nullable=false)
    public String status;
}

package vn.edu.smartcard.backend.equipment;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="equipment_categories")
public class EquipmentCategory extends BaseRow {
    @Column(length=120,nullable=false)
    public String categoryName;
    @Column(length=1000)
    public String description;
    @Column(length=40,nullable=false)
    public String status;
}

package vn.edu.smartcard.backend.auth;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="admin_users")
public class AdminUser extends BaseRow {
    @Column(length=80,nullable=false)
    public String username;
    @Column(length=255,nullable=false)
    public String passwordHash;
    @Column(length=160,nullable=false)
    public String fullName;
    @Column(length=40,nullable=false)
    public String status;
}

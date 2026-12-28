package vn.edu.smartcard.backend.student;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import vn.edu.smartcard.backend.common.BaseRow;
@Entity @Table(name="students")
public class Student extends BaseRow {
    @Column(length=40,nullable=false)
    public String studentCode;
    @Column(length=160,nullable=false)
    public String fullName;
    @Column(nullable=false)
    public LocalDate dateOfBirth;
    @Column(length=20,nullable=false)
    public String gender;
    @Column(length=80,nullable=false)
    public String className;
    @Column(length=160,nullable=false)
    public String faculty;
    @Column(length=160,nullable=false)
    public String email;
    @Column(length=40,nullable=false)
    public String phoneNumber;
    @Lob @Column(columnDefinition="longblob")
    public byte[] photo;
    @Column(length=80)
    public String photoContentType;
    @Column(nullable=false)
    public long profileVersion;
    @Column(length=40,nullable=false)
    public String status;
}

package vn.edu.smartcard.backend.student;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.audit.AuditService;
import vn.edu.smartcard.backend.card.SmartCard;
import java.time.*;
import java.util.*;
import jakarta.validation.constraints.*;
import java.io.*;
import javax.imageio.ImageIO;

@Service @Transactional
public class StudentService {
    public record Input(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,40}") String studentCode,@NotBlank @Size(max=160) String fullName,@NotNull @Past LocalDate dateOfBirth,@Pattern(regexp="[012]") @NotNull String gender,@NotBlank @Size(max=80) String className,@NotBlank @Size(max=160) String faculty,@Email @NotBlank @Size(max=160) String email,@NotBlank @Size(max=40) String phoneNumber){}
    public record View(String id,String studentCode,String fullName,LocalDate dateOfBirth,String gender,String className,String faculty,String email,String phoneNumber,String status,long profileVersion,String photoContentType){}
    private final JpaStore db;private final AuthService auth;private final AuditService audit;private final JdbcTemplate jdbc;private final Clock clock;
    public StudentService(JpaStore db,AuthService auth,AuditService audit,JdbcTemplate jdbc,Clock clock){this.db=db;this.auth=auth;this.audit=audit;this.jdbc=jdbc;this.clock=clock;}
    public static View view(Student r){return new View(r.id,r.studentCode,r.fullName,r.dateOfBirth,r.gender,r.className,r.faculty,r.email,r.phoneNumber,r.status,r.profileVersion,r.photoContentType);}
    public View create(Actor actor,Input i){auth.admin(actor);Student r=new Student();copy(r,i);r.status="ACTIVE";r.profileVersion=1;db.add(r);db.flush();audit.event(actor,"STUDENT_CREATED","Student",r.id);return view(r);}
    public View update(Actor actor,String id,Input i){auth.admin(actor);Student r=db.lock(Student.class,id);copy(r,i);r.profileVersion++;audit.event(actor,"STUDENT_UPDATED","Student",id);return view(r);}
    private void copy(Student r,Input i){r.studentCode=i.studentCode();r.fullName=i.fullName();r.dateOfBirth=i.dateOfBirth();r.gender=i.gender();r.className=i.className();r.faculty=i.faculty();r.email=i.email();r.phoneNumber=i.phoneNumber();}
    public View get(Actor actor,String id){auth.live(actor);if(!actor.admin() && !actor.studentId().equals(id))throw new DomainError("FORBIDDEN",403);return view(db.get(Student.class,id));}
    public PageView<View> list(Actor actor,String search,int page,int size){auth.admin(actor);String where="where lower(r.studentCode) like :q or lower(r.fullName) like :q";var params=Map.of("q","%"+search.toLowerCase(Locale.ROOT)+"%");return new PageView<>(db.list(Student.class,where+" order by r.createdAt desc",params,page,size).stream().map(StudentService::view).toList(),page,size,db.count(Student.class,where,params));}
    public View photo(Actor actor,String id,byte[] data){
        auth.admin(actor);DomainError.require(data.length>0 && data.length<=8*1024*1024,"PHOTO_TOO_LARGE");String type;
        try(var stream=ImageIO.createImageInputStream(new ByteArrayInputStream(data))){
            var readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())throw new DomainError("INVALID_PHOTO",400);var reader=readers.next();
            try {reader.setInput(stream);String format=reader.getFormatName().toLowerCase(Locale.ROOT);DomainError.require(format.equals("jpeg")||format.equals("png"),"INVALID_PHOTO");DomainError.require((long)reader.getWidth(0)*reader.getHeight(0)<=16_000_000,"PHOTO_DIMENSIONS_TOO_LARGE");type=format.equals("jpeg")?"image/jpeg":"image/png";} finally {reader.dispose();}
        }catch(IOException e){throw new DomainError("INVALID_PHOTO",400);}
        Student r=db.lock(Student.class,id);r.photo=data.clone();r.photoContentType=type;r.profileVersion++;audit.event(actor,"STUDENT_PHOTO_UPDATED","Student",id);return view(r);
    }
    public Student image(Actor actor,String id){get(actor,id);Student r=db.get(Student.class,id);if(r.photo==null)throw DomainError.missing();return r;}
    public View status(Actor actor,String id,String status){
        auth.admin(actor);DomainError.require(Set.of("ACTIVE","BLOCKED").contains(status),"INVALID_STUDENT_STATUS");
        var cards=db.list(SmartCard.class,"where r.studentId=:s order by r.id",Map.of("s",id),0,100);for(var c:cards)db.lock(SmartCard.class,c.id);
        Student r=db.lock(Student.class,id);r.status=status;
        if(!status.equals("ACTIVE")){
            jdbc.update("UPDATE auth_sessions SET revoked_at=? WHERE principal_type='USER' AND principal_id=? AND revoked_at IS NULL",java.sql.Timestamp.from(clock.instant()),id);
            jdbc.update("UPDATE auth_challenges SET status='CANCELLED' WHERE card_id IN (SELECT id FROM smart_cards WHERE student_id=?) AND status IN ('NEW','VERIFIED')",id);
        }
        audit.event(actor,"STUDENT_STATUS_CHANGED","Student",id);return view(r);
    }
}

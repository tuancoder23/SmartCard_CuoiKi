package vn.edu.smartcard.backend.equipment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.audit.AuditService;
import java.util.*;
import java.math.BigDecimal;
import jakarta.validation.constraints.*;
@Service @Transactional
public class EquipmentService {
    public record Input(@NotBlank @Size(max=60) String equipmentCode,@NotBlank String categoryId,@NotBlank @Size(max=160) String name,@Size(max=2000) String description,@NotBlank @Size(max=120) String serialNumber,@NotNull @DecimalMin("0.00") @Digits(integer=12,fraction=2) BigDecimal replacementValue,@NotBlank @Pattern(regexp="GOOD|DAMAGED") String physicalCondition){}
    public record CategoryInput(@NotBlank @Size(max=120) String name,@Size(max=1000) String description){}
    public record View(String id,String equipmentCode,String categoryId,String name,String description,String serialNumber,BigDecimal replacementValue,String physicalCondition,String status){}
    public record CategoryView(String id,String name,String description,String status){}
    private final JpaStore db;private final AuthService auth;private final AuditService audit;
    public EquipmentService(JpaStore db,AuthService auth,AuditService audit){this.db=db;this.auth=auth;this.audit=audit;}
    public static View view(Equipment e){return new View(e.id,e.equipmentCode,e.categoryId,e.name,e.description,e.serialNumber,e.replacementValue,e.physicalCondition,e.status);}
    public CategoryView category(Actor actor,CategoryInput i){auth.admin(actor);EquipmentCategory c=new EquipmentCategory();c.categoryName=i.name();c.description=i.description();c.status="ACTIVE";db.add(c);db.flush();audit.event(actor,"CATEGORY_CREATED","EquipmentCategory",c.id);return new CategoryView(c.id,c.categoryName,c.description,c.status);}
    public List<CategoryView> categories(Actor actor){auth.live(actor);return db.list(EquipmentCategory.class,"order by r.categoryName",Map.of(),0,100).stream().map(c->new CategoryView(c.id,c.categoryName,c.description,c.status)).toList();}
    public CategoryView category(Actor actor,String id){auth.admin(actor);EquipmentCategory c=db.get(EquipmentCategory.class,id);return new CategoryView(c.id,c.categoryName,c.description,c.status);}
    public CategoryView updateCategory(Actor actor,String id,CategoryInput input){auth.admin(actor);EquipmentCategory c=db.lock(EquipmentCategory.class,id);c.categoryName=input.name();c.description=input.description();db.flush();audit.event(actor,"CATEGORY_UPDATED","EquipmentCategory",id);return new CategoryView(c.id,c.categoryName,c.description,c.status);}
    public View create(Actor actor,Input i){auth.admin(actor);Equipment e=new Equipment();copy(e,i);e.status="AVAILABLE";db.add(e);db.flush();audit.event(actor,"EQUIPMENT_CREATED","Equipment",e.id);return view(e);}
    public View update(Actor actor,String id,Input i){auth.admin(actor);Equipment e=db.lock(Equipment.class,id);DomainError.require(!Set.of("RESERVED","BORROWED","INSPECTION").contains(e.status),"EQUIPMENT_IN_WORKFLOW");copy(e,i);audit.event(actor,"EQUIPMENT_UPDATED","Equipment",e.id);return view(e);}
    private void copy(Equipment e,Input i){DomainError.require("ACTIVE".equals(db.get(EquipmentCategory.class,i.categoryId()).status),"CATEGORY_NOT_ACTIVE");e.equipmentCode=i.equipmentCode();e.categoryId=i.categoryId();e.name=i.name();e.description=i.description();e.serialNumber=i.serialNumber();e.replacementValue=i.replacementValue();e.physicalCondition=i.physicalCondition();}
    public View state(Actor actor,String id,String state){auth.admin(actor);Equipment e=db.lock(Equipment.class,id);DomainError.require(Set.of("AVAILABLE","MAINTENANCE","RETIRED").contains(state),"INVALID_EQUIPMENT_STATE");DomainError.require(!Set.of("RESERVED","BORROWED","INSPECTION").contains(e.status),"EQUIPMENT_IN_WORKFLOW");e.status=state;audit.event(actor,"EQUIPMENT_STATE_CHANGED","Equipment",id);return view(e);}
    public View get(Actor actor,String id){auth.live(actor);Equipment e=db.get(Equipment.class,id);if(!actor.admin() && e.status.equals("RETIRED"))throw DomainError.missing();return view(e);}
    public PageView<View> list(Actor actor,int page,int size){auth.live(actor);String where=actor.admin()?"":"where r.status<>'RETIRED'";return new PageView<>(db.list(Equipment.class,where+" order by r.equipmentCode",Map.of(),page,size).stream().map(EquipmentService::view).toList(),page,size,db.count(Equipment.class,where,Map.of()));}
}

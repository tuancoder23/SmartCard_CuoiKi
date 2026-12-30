package vn.edu.smartcard.backend.audit;
import org.springframework.stereotype.Service;
import vn.edu.smartcard.backend.common.JpaStore;
import vn.edu.smartcard.backend.auth.Actor;
import org.slf4j.MDC;
import java.util.UUID;
@Service
public class AuditService {
    private final JpaStore db;
    public AuditService(JpaStore db){this.db=db;}
    public void event(Actor actor,String action,String type,String id){
        write(actor,action,type,id,"SUCCESS");
    }
    public void failure(Actor actor,String action,String type,String id){write(actor,action,type,id,"FAILURE");}
    @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void securityFailure(Actor actor,String code){write(actor,"SECURITY_REJECTED_"+code,"SecurityEvent",UUID.randomUUID().toString(),"FAILURE");}
    public void inspection(Actor actor,String action,String type,String id,String studentId,String equipmentId,String businessRequestId,String before,String after,String note,java.time.Instant at){
        AuditLog row=write(actor,action,type,id,"SUCCESS");row.studentId=studentId;row.equipmentId=equipmentId;row.businessRequestId=businessRequestId;
        row.beforeState=before;row.afterState=after;row.note=note.strip();row.createdAt=at;row.updatedAt=at;
    }
    private AuditLog write(Actor actor,String action,String type,String id,String result){
        AuditLog row=new AuditLog();row.actorType=actor==null?"SYSTEM":actor.principalType();row.actorId=actor==null?"00000000-0000-0000-0000-000000000000":actor.principalId();
        row.action=action;row.entityType=type;row.entityId=id;row.result=result;row.requestId=MDC.get("requestId");if(row.requestId==null)row.requestId=UUID.randomUUID().toString();db.add(row);return row;
    }
}

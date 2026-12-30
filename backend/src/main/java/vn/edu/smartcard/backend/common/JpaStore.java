package vn.edu.smartcard.backend.common;
import jakarta.persistence.*;
import org.springframework.stereotype.Repository;
import java.util.*;
@Repository
public class JpaStore {
    @PersistenceContext private EntityManager em;
    public <T> T get(Class<T> type,String id){T row=em.find(type,id);if(row==null)throw DomainError.missing();return row;}
    public <T> T lock(Class<T> type,String id){T row=em.find(type,id,LockModeType.PESSIMISTIC_WRITE);if(row==null)throw DomainError.missing();em.refresh(row,LockModeType.PESSIMISTIC_WRITE);return row;}
    /** Refresh an unmodified lookup hint while locking, without first validating its stale version. */
    public <T> T refreshAndLock(Class<T> type,String id){T row=em.find(type,id);if(row==null)throw DomainError.missing();em.refresh(row,LockModeType.PESSIMISTIC_WRITE);return row;}
    public <T> T add(T row){em.persist(row);return row;}
    public <T> List<T> list(Class<T> type,String where,Map<String,?> params,int page,int size){
        var q=em.createQuery("select r from "+type.getSimpleName()+" r "+where,type);
        params.forEach(q::setParameter);return q.setFirstResult(Math.min(1000000,Math.max(0,page))*Math.min(100,Math.max(1,size))).setMaxResults(Math.min(100,Math.max(1,size))).getResultList();
    }
    public <T> Optional<T> one(Class<T> type,String where,Map<String,?> params){return list(type,where,params,0,1).stream().findFirst();}
    public long count(Class<?> type,String where,Map<String,?> params){var q=em.createQuery("select count(r) from "+type.getSimpleName()+" r "+where,Long.class);params.forEach(q::setParameter);return q.getSingleResult();}
    public void flush(){em.flush();}
}

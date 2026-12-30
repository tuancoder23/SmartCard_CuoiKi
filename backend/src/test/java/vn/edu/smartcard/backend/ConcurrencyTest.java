package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import java.time.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.borrowing.BorrowService;
import org.springframework.beans.factory.annotation.Autowired;
import static org.junit.jupiter.api.Assertions.*;
class ConcurrencyTest extends IntegrationSupport {
    @Autowired BorrowService borrowing;@Autowired CardLoginService login;
    @Autowired vn.edu.smartcard.backend.returning.ReturnService returning;
    @Test void twoAdminSessionsCannotDeliverTheSameRequestTwice()throws Exception{
        TestCard c=card();String request=borrowRequest(c,equipment(),clock.instant().plusSeconds(86400)).path("id").asText();post("/admin/borrow-requests/"+request+"/approve",adminToken,null,200);
        Actor first=actor(adminToken),second=actor(loginAdmin());var input=new BorrowService.Confirmation(true,"Equipment physically checked");
        var result=parallel(()->{borrowing.handover(first,request,input);return true;},()->{borrowing.handover(second,request,input);return true;});assertEquals(1,result.stream().filter(Boolean::booleanValue).count());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_records WHERE request_id=?",Integer.class,request));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action='EQUIPMENT_HANDED_OVER' AND business_request_id=?",Integer.class,request));
    }
    @Test void twoAdminSessionsCannotReceiveAndChargeTheSameReturnTwice()throws Exception{
        TestCard c=card();String b=handover(c,equipment(),clock.instant().plusSeconds(86400)).path("id").asText();String request=post("/user/return-requests",c.token,c.proof(challenge(c,"RETURN_REQUEST",null,b,null)),200).path("id").asText();
        Actor first=actor(adminToken),second=actor(loginAdmin());var input=new vn.edu.smartcard.backend.returning.ReturnService.Confirmation(true,"DAMAGED",new java.math.BigDecimal("50000"),"Damage inspected",null);
        var result=parallel(()->{returning.confirm(first,request,input);return true;},()->{returning.confirm(second,request,input);return true;});assertEquals(1,result.stream().filter(Boolean::booleanValue).count());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM violations WHERE borrow_id=? AND violation_type='DAMAGED'",Integer.class,b));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action='EQUIPMENT_RETURN_CONFIRMED' AND entity_id=?",Integer.class,request));
    }
    @Test void twoAdminsCannotReserveSamePhysicalEquipmentForTwoStudents()throws Exception {
        TestCard one=card(),two=card();String eq=equipment();String a=borrowRequest(one,eq,clock.instant().plusSeconds(3600)).get("id").asText(),b=borrowRequest(two,eq,clock.instant().plusSeconds(3600)).get("id").asText();Actor admin=actor(adminToken);
        var results=parallel(()->{borrowing.approve(admin,a);return true;},()->{borrowing.approve(admin,b);return true;});assertEquals(1,results.stream().filter(Boolean::booleanValue).count());assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_requests WHERE equipment_id=? AND status='APPROVED'",Integer.class,eq));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_records WHERE equipment_id=?",Integer.class,eq));
    }
    @Test void concurrentSameSignedRequestHasOneCommittedEffect()throws Exception {
        TestCard c=card();var p=c.proof(challenge(c,"BORROW_REQUEST",equipment(),null,clock.instant().plusSeconds(3600)));Actor user=actor(c.token);var result=parallel(()->{borrowing.request(user,p);return true;},()->{borrowing.request(user,p);return true;});assertTrue(result.stream().anyMatch(Boolean::booleanValue));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM borrow_requests WHERE authorization_challenge_id=?",Integer.class,p.challengeId()));
    }
    @Test void concurrentLoginProofCreatesOneSession()throws Exception {
        TestCard c=card();var ch=post("/card/auth/challenge",null,Map.of("cardId",c.label),200);c.client.send(0x20,c.pin);String sig=Base64.getEncoder().encodeToString(c.client.send(0x51,Base64.getDecoder().decode(ch.get("apduData").asText())).getData());long before=jdbc.queryForObject("SELECT COUNT(*) FROM auth_sessions WHERE card_id=?",Long.class,c.cardId);
        var results=parallel(()->{login.verify(ch.get("challengeId").asText(),sig);return true;},()->{login.verify(ch.get("challengeId").asText(),sig);return true;});assertEquals(1,results.stream().filter(Boolean::booleanValue).count());assertEquals(before+1,jdbc.queryForObject("SELECT COUNT(*) FROM auth_sessions WHERE card_id=?",Long.class,c.cardId));
    }
    @Test void failedBusinessTransactionDoesNotConsumeChallenge()throws Exception {
        TestCard c=card();String eq=equipment();var p=c.proof(challenge(c,"BORROW_REQUEST",eq,null,clock.instant().plusSeconds(3600)));jdbc.update("UPDATE equipment SET status='MAINTENANCE' WHERE id=?",eq);post("/user/borrow-requests",c.token,p,409);assertEquals("NEW",jdbc.queryForObject("SELECT status FROM auth_challenges WHERE id=?",String.class,p.challengeId()));jdbc.update("UPDATE equipment SET status='AVAILABLE' WHERE id=?",eq);post("/user/borrow-requests",c.token,p,200);
    }
    @Test void concurrentAdminLoginsDoNotDeadlockRateLimitBucket()throws Exception {
        var result=parallel(()->{auth.login(ADMIN,PASSWORD);return true;},()->{auth.login(ADMIN,PASSWORD);return true;});assertEquals(List.of(true,true),result);
    }
    private List<Boolean> parallel(Callable<Boolean> first,Callable<Boolean> second)throws Exception {
        CountDownLatch start=new CountDownLatch(1);try(var pool=Executors.newFixedThreadPool(2)){List<Future<Boolean>> futures=new ArrayList<>();for(var op:List.of(first,second))futures.add(pool.submit(()->{start.await();try{return op.call();}catch(vn.edu.smartcard.backend.common.DomainError|org.springframework.dao.ConcurrencyFailureException e){return false;}}));start.countDown();List<Boolean> results=new ArrayList<>();for(var future:futures)results.add(future.get(30,TimeUnit.SECONDS));return results;}
    }
}

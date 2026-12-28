package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.smartcard.backend.card.CardSequenceService;
import java.util.*;
import java.util.concurrent.*;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
class IssuanceAndDatabaseTest extends IntegrationSupport {
    @Autowired CardSequenceService sequence;@Autowired PlatformTransactionManager manager;
    @Test void concurrentDailySequenceIsUniqueAndChangesAtVietnamMidnight()throws Exception {
        clock.now=Instant.parse("2099-12-30T16:59:59Z");Set<String> ids=ConcurrentHashMap.newKeySet();try(var pool=Executors.newFixedThreadPool(8)){var futures=new ArrayList<Future<?>>();for(int i=0;i<32;i++)futures.add(pool.submit(()->ids.add(sequence.next())));for(var future:futures)future.get(20,TimeUnit.SECONDS);}
        assertEquals(32,ids.size());assertTrue(ids.stream().allMatch(s->s.startsWith("SC-20991230-")));clock.advance(Duration.ofSeconds(2));assertTrue(sequence.next().startsWith("SC-20991231-"));
    }
    @Test void sequenceAllocationSurvivesOuterRollbackWithoutReusingLabel(){
        clock.now=Instant.parse("2098-01-01T00:00:00Z");String[] allocated={null};assertThrows(IllegalStateException.class,()->new TransactionTemplate(manager).execute(tx->{allocated[0]=sequence.next();throw new IllegalStateException("Rollback fixture");}));String next=sequence.next();assertNotEquals(allocated[0],next);
    }
    @Test void dailyLimitIsEnforcedWithoutOverflow(){clock.now=Instant.parse("2097-01-01T00:00:00Z");jdbc.update("INSERT INTO card_daily_sequences VALUES ('2097-01-01',999999,UTC_TIMESTAMP(6)) ON DUPLICATE KEY UPDATE last_sequence=999999");assertEquals("CARD_DAILY_LIMIT_REACHED",assertThrows(vn.edu.smartcard.backend.common.DomainError.class,()->sequence.next()).code);}
    @Test void onlyOneLiveCardPerStudentAndFailedIssuanceAllowsNewUniqueCard()throws Exception {
        String s=student();var first=post("/admin/cards/issuances",adminToken,Map.of("studentId",s),200);post("/admin/cards/issuances",adminToken,Map.of("studentId",s),409);post("/admin/cards/issuances/"+first.get("id").asText()+"/fail",adminToken,Map.of("reason","Reader disconnected"),200);var second=post("/admin/cards/issuances",adminToken,Map.of("studentId",s),200);assertNotEquals(first.at("/card/cardId").asText(),second.at("/card/cardId").asText());
    }
    @Test void originalPhotoLargerThanCardLimitIsStoredAndIssuanceUsesSnapshot()throws Exception {
        String s=student();assertTrue(jdbc.queryForObject("SELECT OCTET_LENGTH(photo) FROM students WHERE id=?",Long.class,s)>4096);
        var issue=post("/admin/cards/issuances",adminToken,Map.of("studentId",s),200);byte[] snapshot=jdbc.queryForObject("SELECT profile_tlv FROM card_issuance_sessions WHERE id=?",byte[].class,issue.get("id").asText());jdbc.update("UPDATE students SET full_name='Updated name',profile_version=profile_version+1 WHERE id=?",s);
        assertArrayEquals(snapshot,Base64.getDecoder().decode(get("/admin/cards/issuances/"+issue.get("id").asText(),adminToken,200).get("profileTlvBase64").asText()));assertTrue(get("/admin/cards",adminToken,200).get("total").asLong()>0);
    }
    @Test void registeredPublicKeyIsImmutableAndCannotBeSharedAcrossCards()throws Exception {
        TestCard one=card();TestCard two=new TestCard();post("/admin/cards/issuances/"+two.issuanceId+"/complete",adminToken,Map.of("publicKey",Base64.getEncoder().encodeToString(one.client.cardPublicKey().getEncoded())),409);
        var issue=post("/admin/cards/issuances",adminToken,Map.of("studentId",student()),200);post("/admin/cards/issuances/"+issue.get("id").asText()+"/complete",adminToken,Map.of("publicKey",Base64.getEncoder().encodeToString(one.client.cardPublicKey().getEncoded())),409);
    }
    @Test void invalidKeyAndUnauthorizedCompletionAreRejected()throws Exception {
        TestCard c=card();var issue=post("/admin/cards/issuances",adminToken,Map.of("studentId",student()),200);String path="/admin/cards/issuances/"+issue.get("id").asText()+"/complete";post(path,c.token,Map.of("publicKey","AA=="),403);post(path,adminToken,Map.of("publicKey","AA=="),400);
    }
    @Test void databaseForeignKeysAndGeneratedUniqueCardConstraintAreActive()throws Exception {
        TestCard c=card();assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->jdbc.update("UPDATE smart_cards SET student_id=? WHERE id=?",UUID.randomUUID().toString(),c.cardId));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->jdbc.update("INSERT INTO smart_cards(id,row_version,created_at,updated_at,card_id,student_id,key_algorithm,applet_aid,status,synced_profile_version) VALUES (?,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),'SC-20990101-999999',?,'RSA-2048-SHA256','F045515549500101','ACTIVE',0)",UUID.randomUUID().toString(),c.studentId));
    }
    @Test void profileUpdateMarksCardOutOfSyncAndBlockingStudentRevokesSession()throws Exception {
        TestCard c=card();jdbc.update("UPDATE students SET profile_version=profile_version+1 WHERE id=?",c.studentId);var cards=get("/admin/cards?studentId="+c.studentId,adminToken,200);assertTrue(cards.at("/items/0/profileSyncRequired").asBoolean());post("/admin/students/"+c.studentId+"/status",adminToken,Map.of("status","BLOCKED"),200);get("/user/profile",c.token,401);
    }
}

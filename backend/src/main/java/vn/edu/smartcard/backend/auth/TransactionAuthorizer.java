package vn.edu.smartcard.backend.auth;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.fasterxml.jackson.databind.ObjectMapper;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.card.*;
import vn.edu.smartcard.backend.borrowing.*;
import vn.edu.smartcard.backend.returning.ReturnRequest;
import vn.edu.smartcard.backend.equipment.Equipment;
import vn.edu.smartcard.backend.config.Policies;
import java.time.*;
import java.util.*;
import java.security.*;
@Service @Transactional
public class TransactionAuthorizer {
    public record Input(String purpose,String equipmentId,String borrowRequestId,String borrowRecordId,String reason,Instant expectedBorrowAt,Instant expectedReturnAt){}
    public record Context(String transactionId,String purpose,String studentId,String cardId,String sessionId,String equipmentId,String targetId,String reason,Instant expectedBorrowAt,Instant expectedReturnAt){}
    public record Claim(AuthChallenge challenge,Context context,boolean replay){}
    private final JpaStore db;private final AuthService auth;private final Clock clock;private final Policies policies;private final EligibilityService eligibility;private final ObjectMapper json;private final SecureRandom random=new SecureRandom();
    public TransactionAuthorizer(JpaStore db,AuthService auth,Clock clock,Policies policies,EligibilityService eligibility,ObjectMapper json){this.db=db;this.auth=auth;this.clock=clock;this.policies=policies;this.eligibility=eligibility;this.json=json;}
    public CardLoginService.ChallengeView create(Actor actor,Input input){
        auth.live(actor);if(input.purpose()==null || !Set.of("BORROW_REQUEST","BORROW_HANDOVER","RETURN_REQUEST","RETURN_CONFIRMATION").contains(input.purpose()))throw new DomainError("INVALID_TRANSACTION_PURPOSE",400);
        String equipmentId,targetId=null;String reason=input.reason()==null?"":input.reason();Instant from=null,due=null;
        if(input.purpose().equals("BORROW_REQUEST")){
            if(reason.isBlank() || reason.length()>1000 || input.equipmentId()==null || input.expectedReturnAt()==null)throw new DomainError("INVALID_BORROW_REQUEST",400);
            equipmentId=input.equipmentId();from=input.expectedBorrowAt()==null?clock.instant():input.expectedBorrowAt();due=input.expectedReturnAt();eligibility.require(actor.studentId(),db.get(Equipment.class,equipmentId),from,due,null);
        } else if(input.purpose().equals("BORROW_HANDOVER")){
            if(input.borrowRequestId()==null)throw new DomainError("BORROW_REQUEST_ID_REQUIRED",400);BorrowRequest r=db.get(BorrowRequest.class,input.borrowRequestId());own(actor,r.studentId);DomainError.require(r.status.equals("APPROVED"),"REQUEST_NOT_APPROVED");equipmentId=r.equipmentId;targetId=r.id;from=r.expectedBorrowAt;due=r.expectedReturnAt;
        } else {
            if(input.borrowRecordId()==null)throw new DomainError("BORROW_RECORD_ID_REQUIRED",400);BorrowRecord b=db.get(BorrowRecord.class,input.borrowRecordId());own(actor,b.studentId);DomainError.require(b.returnedAt==null,"BORROW_ALREADY_RETURNED");equipmentId=b.equipmentId;targetId=b.id;
            if(input.purpose().equals("RETURN_CONFIRMATION")){ReturnRequest r=db.one(ReturnRequest.class,"where r.borrowId=:b and r.status='PENDING'",Map.of("b",b.id)).orElseThrow(DomainError::missing);targetId=r.id;}
        }
        AuthChallenge c=new AuthChallenge();Context context=new Context(c.id,input.purpose(),actor.studentId(),actor.cardId(),actor.sessionId(),equipmentId,targetId,reason,from,due);
        c.cardId=actor.cardId();c.sessionId=actor.sessionId();c.purpose=input.purpose();c.challenge=new byte[32];random.nextBytes(c.challenge);c.transactionContext=serialize(context);c.payloadHash=AuthService.hash(c.transactionContext.getBytes(java.nio.charset.StandardCharsets.UTF_8));c.status="NEW";c.expiresAt=clock.instant().plusSeconds(policies.number("challenge_seconds"));db.add(c);
        SmartCard card=db.get(SmartCard.class,actor.cardId());byte[] data=data(c,context);return new CardLoginService.ChallengeView(c.id,c.purpose,CardLoginService.b64(c.challenge),CardLoginService.b64(data),CardLoginService.b64(CardSignatures.transaction(card.cardId,data)),c.expiresAt,c.id,equipmentId);
    }
    public void authorize(Actor actor,String id,String signature){Claim claim=claim(actor,id,signature,null,false);DomainError.require(Set.of("BORROW_HANDOVER","RETURN_CONFIRMATION").contains(claim.challenge.purpose),"CHALLENGE_PURPOSE_MISMATCH");if(claim.replay)return;claim.challenge.signature=CardSignatures.decode(signature);claim.challenge.status="VERIFIED";}
    public Claim claim(Actor actor,String id,String signature,String expected,boolean allowConsumed){
        auth.live(actor);AuthChallenge hint=db.get(AuthChallenge.class,id);if(!actor.cardId().equals(hint.cardId))throw new DomainError("CHALLENGE_OWNER_MISMATCH",403);
        AuthChallenge c=db.lock(AuthChallenge.class,id);Context ctx=context(c);own(actor,ctx.studentId());DomainError.require(actor.sessionId().equals(c.sessionId),"CHALLENGE_SESSION_MISMATCH");if(expected!=null)DomainError.require(expected.equals(c.purpose),"CHALLENGE_PURPOSE_MISMATCH");
        byte[] provided=CardSignatures.decode(signature);
        if(c.status.equals("CONSUMED") && allowConsumed){DomainError.require(c.signature!=null && MessageDigest.isEqual(c.signature,provided),"CHALLENGE_ALREADY_USED");return new Claim(c,ctx,true);}
        DomainError.require(c.status.equals("NEW") || c.status.equals("VERIFIED"),"CHALLENGE_ALREADY_USED");DomainError.require(clock.instant().isBefore(c.expiresAt),"CHALLENGE_EXPIRED");
        CardSignatures.verify(db.get(SmartCard.class,c.cardId).publicKey,signed(c,ctx),provided);return new Claim(c,ctx,false);
    }
    public Claim administrativeClaim(String id,String expected,String target){
        AuthChallenge hint=db.get(AuthChallenge.class,id);db.lock(SmartCard.class,hint.cardId);AuthChallenge c=db.lock(AuthChallenge.class,id);Context ctx=context(c);
        DomainError.require(c.purpose.equals(expected) && Objects.equals(ctx.targetId(),target),"CHALLENGE_PURPOSE_OR_TARGET_MISMATCH");
        auth.live(new Actor(c.sessionId,"USER",ctx.studentId(),c.cardId,ctx.studentId()));DomainError.require(c.status.equals("VERIFIED"),"TRANSACTION_PROOF_REQUIRED");DomainError.require(clock.instant().isBefore(c.expiresAt),"CHALLENGE_EXPIRED");CardSignatures.verify(db.get(SmartCard.class,c.cardId).publicKey,signed(c,ctx),c.signature);return new Claim(c,ctx,false);
    }
    public void consume(Claim claim,String result,String signature){AuthChallenge c=claim.challenge;c.status="CONSUMED";c.consumedAt=clock.instant();c.resultId=result;if(signature!=null)c.signature=CardSignatures.decode(signature);}
    private Context context(AuthChallenge c){
        DomainError.require(c.transactionContext!=null && AuthService.hash(c.transactionContext.getBytes(java.nio.charset.StandardCharsets.UTF_8)).equals(c.payloadHash),"CHALLENGE_CONTEXT_INVALID");
        try {Context ctx=json.readValue(c.transactionContext,Context.class);DomainError.require(ctx.transactionId().equals(c.id) && ctx.purpose().equals(c.purpose) && ctx.cardId().equals(c.cardId) && ctx.sessionId().equals(c.sessionId),"CHALLENGE_CONTEXT_INVALID");return ctx;}catch(java.io.IOException e){throw new DomainError("CHALLENGE_CONTEXT_INVALID",409);}
    }
    private byte[] signed(AuthChallenge c,Context ctx){return CardSignatures.transaction(db.get(SmartCard.class,c.cardId).cardId,data(c,ctx));}
    private byte[] data(AuthChallenge c,Context ctx){return CardSignatures.transactionData(c.id,(byte)(c.purpose.startsWith("BORROW")?1:2),ctx.equipmentId,c.challenge);}
    private String serialize(Context context){try{return json.writeValueAsString(context);}catch(java.io.IOException e){throw new IllegalStateException(e);}}
    private void own(Actor a,String student){if(!a.studentId().equals(student))throw new DomainError("FORBIDDEN",403);}
}

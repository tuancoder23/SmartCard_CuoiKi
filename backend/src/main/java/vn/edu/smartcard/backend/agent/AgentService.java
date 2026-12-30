package vn.edu.smartcard.backend.agent;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.card.*;
import vn.edu.smartcard.backend.student.*;
import vn.edu.smartcard.backend.common.*;
import vn.edu.smartcard.backend.audit.AuditService;
import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** Outbound-only workstation pairing. An agent token is never an administrator session. */
@Service @Transactional
public class AgentService {
    public record Pairing(String id,String code,Instant expiresAt){}
    public record Paired(String id,String token,Instant expiresAt){}
    public record Reader(@NotBlank @Size(max=250) String name,boolean present){}
    public record Heartbeat(@NotNull @Size(max=32) List<@Valid Reader> readers){}
    public record ReaderView(String name,boolean present,String appletStatus,Instant checkedAt,boolean ready){}
    public record AgentView(String id,Instant expiresAt,Instant lastSeenAt,boolean connected,List<ReaderView> readers,boolean trusted,String name,String deviceId,String registrationStatus,Instant credentialExpiresAt,Instant registeredAt,String registeredBy,Instant revokedAt){}
    public record Create(@NotBlank @Pattern(regexp="INSPECT|ISSUE|RECONCILE_ISSUANCE|LOCK_CHIP|UNLOCK_CHIP|SYNC_PROFILE") String operation,
                         @Size(max=36) String targetId,@NotBlank @Size(max=250) String reader,@NotNull UUID requestId){}
    public record JobView(String id,String operation,String targetId,String reader,String status,String stage,Instant expiresAt,String cardLabel,String fingerprint,String resultJson){}
    public record Claim(String id,String operation,String reader,String nonce,String cardLabel,String expectedFingerprint,String profileTlvBase64,String photoBase64,long profileVersion){}
    public record Progress(@NotBlank @Size(max=80) String nonce,@NotBlank @Pattern(regexp="INITIALIZED|PROFILE_WRITTEN|PHOTO_WRITTEN|WAITING_FOR_HOLDER_PIN") String stage,
                           @Size(max=18) String cardLabel,@Size(max=1500) String publicKey){}
    public record Result(@NotBlank @Size(max=80) String nonce,boolean success,
                         @Pattern(regexp="NO_READER|CARD_ABSENT|WRONG_APPLET|CARD_ALREADY_ISSUED|CARD_MISMATCH|APDU_FAILED|CARD_REMOVED|PARTIAL_ISSUANCE|HOLDER_PIN_REJECTED|FIRST_PIN_CHANGE_REQUIRED|IO_FAILURE|RECEIPT_REQUIRED|AGENT_FAILURE") String errorCode,
                         @Size(max=18) String cardLabel,@Size(max=1500) String publicKey,@Size(max=16) String chipStatus,long profileVersion){}
    private static final Set<String> ISSUANCE=Set.of("ISSUE","RECONCILE_ISSUANCE");
    private final JpaStore db;private final AuthService auth;private final CardService cards;private final AuditService audit;private final Clock clock;private final ObjectMapper json;
    private final SecureRandom random=new SecureRandom();
    public AgentService(JpaStore db,AuthService auth,CardService cards,AuditService audit,Clock clock,ObjectMapper json){this.db=db;this.auth=auth;this.cards=cards;this.audit=audit;this.clock=clock;this.json=json;}
    private String secret(){byte[] bytes=new byte[32];random.nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
    private String hash(String s){return AuthService.hash(s.getBytes(StandardCharsets.US_ASCII));}
    private String encode(Object o){try{return json.writeValueAsString(o);}catch(Exception e){throw new IllegalStateException("Invalid agent document");}}
    private Actor operator(CardAgent a){return operator(a.adminSessionId);}
    private Actor operator(CardAgentJob j){return operator(j.adminSessionId);}
    private Actor operator(String sessionId){
        AuthSession s=db.get(AuthSession.class,sessionId);
        if(!"ADMIN".equals(s.principalType))throw new DomainError("AGENT_INVALID",401);
        return auth.admin(new Actor(s.id,"ADMIN",s.principalId,null,null));
    }
    private CardAgent owned(Actor actor,String id){CardAgent hint=db.get(CardAgent.class,id);if(hint.deviceId==null)auth.admin(actor);CardAgent a=db.lock(CardAgent.class,id);if(a.deviceId!=null)auth.admin(actor);if(a.deviceId==null ? !a.adminSessionId.equals(actor.sessionId()) : !actor.principalId().equals(a.registeredBy))throw new DomainError("AGENT_FORBIDDEN",403);return a;}
    private CardAgent authenticated(String header){
        if(header==null || !header.matches("Bearer [A-Za-z0-9_-]{43}"))throw new DomainError("AGENT_INVALID",401);
        CardAgent hint=db.one(CardAgent.class,"where r.tokenHash=:h",Map.of("h",hash(header.substring(7)))).orElseThrow(()->new DomainError("AGENT_INVALID",401));
        // Lock the administrator session before the workstation to keep a consistent lock order.
        if(hint.deviceId==null)operator(hint);CardAgent a=db.lock(CardAgent.class,hint.id);
        if(a.deviceId!=null){TrustedAgentService.validate(a,clock.instant());if(!"ACTIVE".equals(db.get(AdminUser.class,a.registeredBy).status))throw new DomainError("AGENT_REVOKED",401);}
        if(a.pairedAt==null || !clock.instant().isBefore(a.expiresAt))throw new DomainError(a.deviceId==null?"AGENT_INVALID":"AGENT_TOKEN_EXPIRED",401);return a;
    }
    public Pairing pairing(Actor actor){
        auth.admin(actor);CardAgent a=new CardAgent();a.adminSessionId=actor.sessionId();String code=secret();a.pairHash=hash(code);a.expiresAt=clock.instant().plusSeconds(120);db.add(a);audit.event(actor,"AGENT_PAIRING_CREATED","CardAgent",a.id);return new Pairing(a.id,code,a.expiresAt);
    }
    CardAgent consumePairing(String code){
        if(code==null || !code.matches("[A-Za-z0-9_-]{43}"))throw new DomainError("PAIRING_CODE_INVALID",401);
        CardAgent hint=db.one(CardAgent.class,"where r.pairHash=:h",Map.of("h",hash(code))).orElseThrow(()->new DomainError("PAIRING_CODE_INVALID",401));
        if(hint.pairedAt!=null)throw new DomainError("PAIRING_CODE_ALREADY_USED",401);
        try{operator(hint);}catch(DomainError e){throw new DomainError("ADMIN_SESSION_EXPIRED",401);}
        CardAgent a=db.refreshAndLock(CardAgent.class,hint.id);
        if(a.pairedAt!=null)throw new DomainError("PAIRING_CODE_ALREADY_USED",401);
        if(!clock.instant().isBefore(a.expiresAt))throw new DomainError("PAIRING_CODE_EXPIRED",401);
        return a;
    }
    public Paired pair(String code){
        CardAgent a=consumePairing(code);Actor actor=operator(a);
        String token=secret();a.tokenHash=hash(token);a.pairedAt=clock.instant();a.expiresAt=clock.instant().plusSeconds(1800);
        Instant sessionExpiry=db.get(AuthSession.class,a.adminSessionId).expiresAt;if(a.expiresAt.isAfter(sessionExpiry))a.expiresAt=sessionExpiry;
        audit.event(actor,"AGENT_PAIRED","CardAgent",a.id);return new Paired(a.id,token,a.expiresAt);
    }
    public void heartbeat(String header,Heartbeat input){CardAgent a=authenticated(header);a.lastSeenAt=clock.instant();a.readersJson=encode(input.readers());if(input.readers().stream().noneMatch(r->r.present() && r.name().equals(a.inspectedReader))){a.inspectedAt=null;a.inspectedStatus=null;}}
    private List<Reader> readers(CardAgent a){if(a.readersJson==null)return List.of();try{return Arrays.asList(json.readValue(a.readersJson,Reader[].class));}catch(Exception e){return List.of();}}
    public List<AgentView> agents(Actor actor){
        auth.admin(actor);return db.list(CardAgent.class,"where r.adminSessionId=:s or r.registeredBy=:p order by r.createdAt desc",Map.of("s",actor.sessionId(),"p",actor.principalId()),0,100).stream().map(a->{
            boolean trusted=a.deviceId!=null;
            String state=a.revokedAt!=null?"REVOKED":trusted?(clock.instant().isBefore(a.credentialExpiresAt)?"REGISTERED":"EXPIRED"):(a.pairedAt==null?"PAIRING":"SESSION_BOUND");
            boolean connected=a.pairedAt!=null && a.revokedAt==null && a.lastSeenAt!=null && a.lastSeenAt.isAfter(clock.instant().minusSeconds(15)) && clock.instant().isBefore(a.expiresAt) && (!trusted || "REGISTERED".equals(state));
            return new AgentView(a.id,a.expiresAt,a.lastSeenAt,connected,connected?readers(a).stream().map(r->{boolean fresh=r.present() && r.name().equals(a.inspectedReader) && a.inspectedAt!=null && a.inspectedAt.isAfter(clock.instant().minusSeconds(60));return new ReaderView(r.name(),r.present(),fresh?a.inspectedStatus:null,fresh?a.inspectedAt:null,fresh && "00000000".equals(a.inspectedStatus));}).toList():List.of(),trusted,a.agentName,a.deviceId,state,a.credentialExpiresAt,a.registeredAt,a.registeredBy,a.revokedAt);
        }).toList();
    }
    public JobView create(Actor actor,String agentId,Create input){
        CardAgent a=owned(actor,agentId);DomainError.require(a.pairedAt!=null && a.revokedAt==null && clock.instant().isBefore(a.expiresAt),"AGENT_OFFLINE");
        if(a.deviceId!=null){TrustedAgentService.validate(a,clock.instant());DomainError.require(a.lastSeenAt!=null && a.lastSeenAt.isAfter(clock.instant().minusSeconds(15)),"AGENT_OFFLINE");DomainError.require(readers(a).stream().anyMatch(r->r.name().equals(input.reader()) && r.present()),"CARD_NOT_READY");if(input.operation().equals("ISSUE"))DomainError.require(input.reader().equals(a.inspectedReader) && "00000000".equals(a.inspectedStatus) && a.inspectedAt!=null && a.inspectedAt.isAfter(clock.instant().minusSeconds(60)),"CARD_NOT_READY");}
        var previous=db.one(CardAgentJob.class,"where r.requestId=:r",Map.of("r",input.requestId().toString()));
        if(previous.isPresent()){CardAgentJob j=previous.get();DomainError.require(j.agentId.equals(a.id) && j.adminSessionId.equals(actor.sessionId()) && j.operation.equals(input.operation()) && Objects.equals(j.targetId,input.targetId()) && j.reader.equals(input.reader()),"AGENT_IDEMPOTENCY_CONFLICT");return view(j);}
        DomainError.require(db.count(CardAgentJob.class,"where r.agentId=:a and r.status in ('QUEUED','RUNNING') and r.expiresAt>:n",Map.of("a",a.id,"n",clock.instant()))==0,"AGENT_BUSY");
        String label=null;
        if(ISSUANCE.contains(input.operation())){
            DomainError.require(input.targetId()!=null,"ISSUANCE_REQUIRED");db.lock(IssuanceSession.class,input.targetId());var s=cards.get(actor,input.targetId());
            DomainError.require("ISSUING".equals(s.status()) && clock.instant().isBefore(s.expiresAt()),"ISSUANCE_NOT_OPEN");
            DomainError.require(db.get(IssuanceSession.class,input.targetId()).initiatedBy.equals(actor.principalId()),"ISSUANCE_OPERATOR_MISMATCH");label=s.card().cardId();
            DomainError.require(db.count(CardAgentJob.class,"where r.targetId=:t and r.operation in ('ISSUE','RECONCILE_ISSUANCE') and r.status in ('QUEUED','RUNNING') and r.expiresAt>:n",Map.of("t",input.targetId(),"n",clock.instant()))==0,"ISSUANCE_JOB_IN_PROGRESS");
            if(input.operation().equals("ISSUE"))DomainError.require(db.count(CardAgentJob.class,"where r.targetId=:t and r.operation='ISSUE'",Map.of("t",input.targetId()))==0,"ISSUANCE_RECONCILIATION_REQUIRED");
        }else if(!input.operation().equals("INSPECT")){
            DomainError.require(input.targetId()!=null,"CARD_REQUIRED");SmartCard card=db.get(SmartCard.class,input.targetId());
            DomainError.require(Set.of("ACTIVE","LOCKED","ISSUED_PENDING_VERIFICATION").contains(card.status),"CARD_NOT_AVAILABLE");label=card.cardId;
        }
        CardAgentJob j=new CardAgentJob();j.agentId=a.id;j.adminSessionId=actor.sessionId();j.operation=input.operation();j.targetId=input.targetId();j.requestId=input.requestId().toString();j.reader=input.reader();j.cardLabel=label;j.status="QUEUED";j.stage="QUEUED";j.expiresAt=clock.instant().plusSeconds(300);db.add(j);audit.event(actor,"AGENT_JOB_CREATED","CardAgentJob",j.id);return view(j);
    }
    public JobView job(Actor actor,String id){CardAgentJob j=db.get(CardAgentJob.class,id);owned(actor,j.agentId);return view(j);}
    public List<JobView> history(Actor actor,String id){auth.admin(actor);IssuanceSession s=db.get(IssuanceSession.class,id);if(!s.initiatedBy.equals(actor.principalId()))throw new DomainError("ISSUANCE_OPERATOR_MISMATCH",403);return db.list(CardAgentJob.class,"where r.targetId=:t and r.operation in ('ISSUE','RECONCILE_ISSUANCE') order by r.createdAt desc",Map.of("t",id),0,100).stream().map(this::view).toList();}
    private JobView view(CardAgentJob j){String status=Set.of("QUEUED","RUNNING").contains(j.status) && !clock.instant().isBefore(j.expiresAt)?"EXPIRED":j.status;return new JobView(j.id,j.operation,j.targetId,j.reader,status,j.stage,j.expiresAt,j.cardLabel,j.fingerprint,j.resultJson);}
    public Claim claim(String header){
        CardAgent a=authenticated(header);a.lastSeenAt=clock.instant();
        var found=db.one(CardAgentJob.class,"where r.agentId=:a and r.status='QUEUED' and r.expiresAt>:n order by r.createdAt",Map.of("a",a.id,"n",clock.instant()));if(found.isEmpty())return null;
        CardAgentJob j=db.lock(CardAgentJob.class,found.get().id);j.status="RUNNING";j.stage="CLAIMED";if(!j.operation.equals("INSPECT")){a.inspectedAt=null;a.inspectedStatus=null;}String nonce=secret();j.nonceHash=hash(nonce);
        String profile=null,photo=null,fingerprint=null;long version=0;Actor actor;
        try{actor=operator(j);}catch(DomainError e){j.status="FAILED";j.stage="ADMIN_SESSION_EXPIRED";return null;}
        if(ISSUANCE.contains(j.operation)){
            var s=cards.get(actor,j.targetId);DomainError.require("ISSUING".equals(s.status()) && clock.instant().isBefore(s.expiresAt()),"ISSUANCE_NOT_OPEN");
            profile=s.profileTlvBase64();photo=Base64.getEncoder().encodeToString(cards.photo(actor,j.targetId).photo);version=db.get(IssuanceSession.class,j.targetId).profileVersion;
            if(j.operation.equals("RECONCILE_ISSUANCE"))fingerprint=db.one(CardAgentJob.class,"where r.targetId=:t and r.operation='ISSUE' and r.fingerprint is not null order by r.createdAt desc",Map.of("t",j.targetId)).map(r->r.fingerprint).orElseThrow(()->new DomainError("ISSUANCE_RECEIPT_UNAVAILABLE",409));
        }else if(j.targetId!=null){
            SmartCard c=db.get(SmartCard.class,j.targetId);fingerprint=c.publicKeyFingerprint;
            if(j.operation.equals("SYNC_PROFILE")){Student s=db.get(Student.class,c.studentId);DomainError.require(s.photo!=null,"STUDENT_PHOTO_REQUIRED");profile=Base64.getEncoder().encodeToString(CardService.profile(s));photo=Base64.getEncoder().encodeToString(s.photo);version=s.profileVersion;}
        }
        return new Claim(j.id,j.operation,j.reader,nonce,j.cardLabel,fingerprint,profile,photo,version);
    }
    private CardAgentJob running(CardAgent a,String id,String nonce){CardAgentJob j=db.lock(CardAgentJob.class,id);operator(j);if(!j.agentId.equals(a.id) || j.nonceHash==null || !j.nonceHash.equals(hash(nonce)))throw new DomainError("AGENT_OPERATION_INVALID",403);DomainError.require(clock.instant().isBefore(j.expiresAt),"AGENT_OPERATION_EXPIRED");return j;}
    public void progress(String header,String id,Progress input){
        CardAgent a=authenticated(header);CardAgentJob j=running(a,id,input.nonce());DomainError.require(j.status.equals("RUNNING"),"AGENT_JOB_NOT_RUNNING");
        if(input.publicKey()!=null){DomainError.require("ISSUE".equals(j.operation) && "INITIALIZED".equals(input.stage()) && Objects.equals(j.cardLabel,input.cardLabel()),"CARD_CONTEXT_MISMATCH");String fp=AuthService.hash(CardSignatures.publicKey(CardSignatures.decode(input.publicKey())).getEncoded());DomainError.require(j.fingerprint==null || j.fingerprint.equals(fp),"PUBLIC_KEY_IMMUTABLE");j.fingerprint=fp;j.publicKey=input.publicKey();}
        j.stage=input.stage();a.lastSeenAt=clock.instant();
    }
    public JobView complete(String header,String id,Result input){
        CardAgent a=authenticated(header);CardAgentJob j=running(a,id,input.nonce());String document=encode(new Result("",input.success(),input.errorCode(),input.cardLabel(),input.publicKey(),input.chipStatus(),input.profileVersion()));
        if(!j.status.equals("RUNNING")){DomainError.require(document.equals(j.resultJson),"AGENT_REPLAY_CONFLICT");return view(j);}
        if(input.success()){
            if(j.targetId!=null){DomainError.require(Objects.equals(j.cardLabel,input.cardLabel()),"CARD_CONTEXT_MISMATCH");DomainError.require(input.publicKey()!=null,"CARD_PUBLIC_KEY_REQUIRED");String fp=AuthService.hash(CardSignatures.publicKey(CardSignatures.decode(input.publicKey())).getEncoded());
                if(ISSUANCE.contains(j.operation)){
                    String expected=j.fingerprint;
                    if(j.operation.equals("RECONCILE_ISSUANCE"))expected=db.one(CardAgentJob.class,"where r.targetId=:t and r.operation='ISSUE' and r.fingerprint is not null",Map.of("t",j.targetId)).map(r->r.fingerprint).orElse(null);
                    DomainError.require(expected!=null && expected.equals(fp),"CARD_CONTEXT_MISMATCH");
                    DomainError.require("02010300".equals(input.chipStatus()),"ISSUANCE_CHIP_NOT_FINALIZED");cards.complete(operator(j),j.targetId,input.publicKey());
                }else{
                    SmartCard card=db.get(SmartCard.class,j.targetId);DomainError.require(fp.equals(card.publicKeyFingerprint),"CARD_CONTEXT_MISMATCH");
                    if(j.operation.equals("SYNC_PROFILE"))cards.synced(operator(j),j.targetId,input.profileVersion());
                }
                j.fingerprint=fp;j.publicKey=input.publicKey();
            }
            j.status="SUCCEEDED";j.stage="COMPLETED";
        }else{DomainError.require(input.errorCode()!=null,"AGENT_ERROR_REQUIRED");j.status="FAILED";j.stage=input.errorCode();}
        if(j.operation.equals("INSPECT")){a.inspectedReader=j.reader;a.inspectedStatus=input.success()?input.chipStatus():null;a.inspectedAt=input.success()?clock.instant():null;}
        j.resultJson=document;Actor actor=operator(j);audit.event(actor,input.success()?"AGENT_JOB_SUCCEEDED":"AGENT_JOB_FAILED","CardAgentJob",j.id);return view(j);
    }
}

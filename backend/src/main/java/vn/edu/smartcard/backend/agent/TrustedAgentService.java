package vn.edu.smartcard.backend.agent;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.time.*;
import java.util.*;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.audit.AuditService;
import vn.edu.smartcard.backend.common.*;

/** Device identity is separate from both issuer authority and job authorization. */
@Service @Transactional
public class TrustedAgentService {
    public record Registration(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String code,
        @NotNull UUID deviceId,@NotBlank @Size(max=100) String name,@NotBlank @Size(max=200) String publicKey){}
    public record Device(@NotNull UUID agentId,@NotNull UUID deviceId){}
    public record Challenge(String nonce,String payload,Instant expiresAt){}
    public record Proof(@NotNull UUID agentId,@NotNull UUID deviceId,
        @NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String nonce,@NotBlank @Size(max=120) String signature){}
    public record Registered(String id,Instant credentialExpiresAt){}
    private final JpaStore db;private final AuthService auth;private final AgentService agents;
    private final AuditService audit;private final Clock clock;private final SecureRandom random=new SecureRandom();
    public TrustedAgentService(JpaStore db,AuthService auth,AgentService agents,AuditService audit,Clock clock){this.db=db;this.auth=auth;this.agents=agents;this.audit=audit;this.clock=clock;}
    private String secret(){byte[] bytes=new byte[32];random.nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
    private static PublicKey publicKey(String encoded){
        try{
            PublicKey key=KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(encoded)));
            AlgorithmParameters params=AlgorithmParameters.getInstance("EC");params.init(new ECGenParameterSpec("secp256r1"));
            var expected=params.getParameterSpec(ECParameterSpec.class);
            if(!(key instanceof ECPublicKey ec) || !ec.getParams().getOrder().equals(expected.getOrder()) || !ec.getParams().getGenerator().equals(expected.getGenerator()))throw new GeneralSecurityException();
            return key;
        }catch(Exception e){throw new DomainError("DEVICE_KEY_INVALID",400);}
    }
    public Registered register(Registration input){
        publicKey(input.publicKey());
        CardAgent a=agents.consumePairing(input.code());
        if(a.deviceId!=null)throw new DomainError("PAIRING_CODE_ALREADY_USED",401);
        if(db.count(CardAgent.class,"where r.deviceId=:d",Map.of("d",input.deviceId().toString()))!=0)throw new DomainError("DEVICE_ALREADY_REGISTERED",409);
        AuthSession session=db.get(AuthSession.class,a.adminSessionId);
        a.deviceId=input.deviceId().toString();a.agentName=input.name();a.devicePublicKey=input.publicKey();
        a.registeredBy=session.principalId;a.registeredAt=clock.instant();a.pairedAt=clock.instant();
        a.credentialExpiresAt=clock.instant().plus(Duration.ofDays(90));a.expiresAt=clock.instant();a.tokenHash=null;
        audit.event(new Actor(session.id,"ADMIN",session.principalId,null,null),"TRUSTED_AGENT_REGISTERED","CardAgent",a.id);
        return new Registered(a.id,a.credentialExpiresAt);
    }
    private CardAgent device(UUID id,UUID device){
        CardAgent a=db.one(CardAgent.class,"where r.id=:id and r.deviceId=:d",Map.of("id",id.toString(),"d",device.toString())).orElseThrow(()->new DomainError("DEVICE_AUTH_INVALID",401));
        a=db.lock(CardAgent.class,a.id);validate(a,clock.instant());
        if(!"ACTIVE".equals(db.get(AdminUser.class,a.registeredBy).status))throw new DomainError("AGENT_REVOKED",401);
        return a;
    }
    static void validate(CardAgent a,Instant now){
        if(a.revokedAt!=null)throw new DomainError("AGENT_REVOKED",401);
        if(a.deviceId==null || a.credentialExpiresAt==null || !now.isBefore(a.credentialExpiresAt))throw new DomainError("DEVICE_CREDENTIAL_EXPIRED",401);
    }
    public Challenge challenge(Device input){
        CardAgent a=device(input.agentId(),input.deviceId());
        if(a.challengeWindow==null || !clock.instant().isBefore(a.challengeWindow.plusSeconds(60))){a.challengeWindow=clock.instant();a.challengeCount=0;}
        if(a.challengeCount>=12)throw new DomainError("DEVICE_AUTH_RATE_LIMITED",429);
        a.challengeCount++;a.challengeNonce=secret();a.challengeExpiresAt=clock.instant().plusSeconds(30).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        return new Challenge(a.challengeNonce,Base64.getEncoder().encodeToString(payload(a)),a.challengeExpiresAt);
    }
    private byte[] payload(CardAgent a){return ("SMARTCARD-AGENT-AUTH-v1\n"+a.id+"\n"+a.deviceId+"\n"+a.challengeNonce+"\n"+a.challengeExpiresAt).getBytes(StandardCharsets.US_ASCII);}
    public AgentService.Paired authenticate(Proof input){
        CardAgent a=device(input.agentId(),input.deviceId());
        if(a.challengeNonce==null || !a.challengeNonce.equals(input.nonce()) || !clock.instant().isBefore(a.challengeExpiresAt))throw new DomainError("DEVICE_AUTH_INVALID",401);
        try{Signature verifier=Signature.getInstance("SHA256withECDSA");verifier.initVerify(publicKey(a.devicePublicKey));verifier.update(payload(a));if(!verifier.verify(Base64.getDecoder().decode(input.signature())))throw new GeneralSecurityException();}
        catch(Exception e){throw new DomainError("DEVICE_AUTH_INVALID",401);}
        a.challengeNonce=null;a.challengeExpiresAt=null;
        String token=secret();a.tokenHash=AuthService.hash(token.getBytes(StandardCharsets.US_ASCII));a.expiresAt=clock.instant().plusSeconds(600);
        if(a.expiresAt.isAfter(a.credentialExpiresAt))a.expiresAt=a.credentialExpiresAt;
        return new AgentService.Paired(a.id,token,a.expiresAt);
    }
    public void revoke(Actor actor,String id){
        CardAgent a=db.lock(CardAgent.class,id);auth.admin(actor);
        if(a.deviceId==null || !actor.principalId().equals(a.registeredBy))throw new DomainError("AGENT_FORBIDDEN",403);
        a.revokedAt=clock.instant();a.revokedBy=actor.principalId();a.tokenHash=null;a.challengeNonce=null;a.readersJson=null;
        audit.event(actor,"TRUSTED_AGENT_REVOKED","CardAgent",a.id);
    }
}

package vn.edu.smartcard.agent;

import java.security.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import static vn.edu.smartcard.agent.AgentProtocol.*;

/** Only authentication/heartbeat/polling reconnect. A claimed card mutation is never reissued. */
public final class TrustedConnection {
    public record Challenge(String nonce,String payload,String expiresAt){}
    public record Registered(String id,String credentialExpiresAt){}
    private final BackendChannel backend;private final DeviceVault.Credential credential;
    public TrustedConnection(BackendChannel backend,DeviceVault.Credential credential){
        if(!backend.endpoint().equals(credential.backend()))throw new IllegalArgumentException("BACKEND_CONFIGURATION_MISMATCH");
        this.backend=backend;this.credential=credential;
    }
    public Paired authenticate()throws Exception{
        Map<String,String> identity=Map.of("agentId",credential.agentId(),"deviceId",credential.deviceId());
        Challenge c=backend.post("auth/challenge",identity,Challenge.class);
        byte[] payload=Base64.getDecoder().decode(c.payload());
        // Refuse to sign an arbitrary payload supplied by a server.
        String expected="SMARTCARD-AGENT-AUTH-v1\n"+credential.agentId()+"\n"+credential.deviceId()+"\n"+c.nonce()+"\n"+c.expiresAt();
        if(!Arrays.equals(payload,expected.getBytes(java.nio.charset.StandardCharsets.US_ASCII)) || !c.nonce().matches("[A-Za-z0-9_-]{43}"))throw new GeneralSecurityException("DEVICE_AUTH_CONTEXT_INVALID");
        Signature signer=Signature.getInstance("SHA256withECDSA");signer.initSign(DeviceVault.privateKey(credential));signer.update(payload);
        Paired result=backend.post("auth/verify",Map.of("agentId",credential.agentId(),"deviceId",credential.deviceId(),"nonce",c.nonce(),"signature",Base64.getEncoder().encodeToString(signer.sign())),Paired.class);
        if(!result.id().equals(credential.agentId()))throw new GeneralSecurityException("DEVICE_AUTH_CONTEXT_INVALID");backend.token(result.token());return result;
    }
    public static boolean permanent(BackendChannel.BackendFailure e){return Set.of("AGENT_REVOKED","DEVICE_CREDENTIAL_EXPIRED","DEVICE_AUTH_INVALID").contains(e.code) || e.status==403;}
    public static long delay(int failures){long upper=Math.min(30000,1000L<<Math.min(5,Math.max(0,failures-1)));return ThreadLocalRandom.current().nextLong(Math.max(1,upper/2),upper+1);}
}

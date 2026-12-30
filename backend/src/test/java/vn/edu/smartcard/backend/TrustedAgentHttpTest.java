package vn.edu.smartcard.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import vn.edu.smartcard.agent.*;
import java.nio.file.Path;
import java.util.*;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

/** Actual HTTP + MySQL + Windows DPAPI, no physical/simulator APDU traffic. */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class TrustedAgentHttpTest extends IntegrationSupport {
    @LocalServerPort int port;
    @TempDir Path profile;
    @Test void liveOpenApiDocumentsTrustedDeviceAuthentication()throws Exception{
        String document=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v3/api-docs")).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()).andReturn().getResponse().getContentAsString();
        var api=json.readTree(document);assertTrue(api.path("paths").has("/api/v1/agent/auth/verify"));assertTrue(api.path("paths").has("/api/v1/admin/card-agents/{id}/revoke"));assertFalse(document.contains("devicePrivateKey"));
        if(Boolean.getBoolean("smartcard.exportOpenApi"))java.nio.file.Files.writeString(Path.of("..","docs","OPENAPI_TRUSTED_AGENT.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(api));
    }
    @Test void savedDeviceRestartsAuthenticatesRenewsAndIsRevokedOverRealHttp()throws Exception{
        String base="http://127.0.0.1:"+port+"/api/v1/agent/";
        var pairing=post("/admin/card-agents/pairings",adminToken,Map.of(),200);
        var key=DeviceVault.newDeviceKey();String device=UUID.randomUUID().toString();
        BackendChannel first=new BackendChannel(base);
        var registered=first.post("register",Map.of("code",pairing.path("code").asText(),"deviceId",device,"name","HTTP integration","publicKey",Base64.getEncoder().encodeToString(key.getPublic().getEncoded())),TrustedConnection.Registered.class);
        var credential=new DeviceVault.Credential(base,registered.id(),device,"HTTP integration",Base64.getEncoder().encodeToString(key.getPrivate().getEncoded()),Base64.getEncoder().encodeToString(key.getPublic().getEncoded()),"unused.p12","issuer",null);
        try(var vault=new DeviceVault(profile)){vault.save(credential);new TrustedConnection(first,vault.load()).authenticate();}
        first.post("heartbeat",new AgentProtocol.Heartbeat(List.of()),Void.class);
        // New Agent and HTTP client, reloading actual protected bytes rather than using the old token.
        BackendChannel restarted=new BackendChannel(base);
        try(var vault=new DeviceVault(profile)){new TrustedConnection(restarted,vault.load()).authenticate();}
        restarted.post("heartbeat",new AgentProtocol.Heartbeat(List.of()),Void.class);
        clock.advance(Duration.ofSeconds(601));
        assertEquals("AGENT_TOKEN_EXPIRED",assertThrows(BackendChannel.BackendFailure.class,()->restarted.post("claim",Map.of(),AgentProtocol.Claim.class)).code);
        new TrustedConnection(restarted,credential).authenticate();restarted.post("heartbeat",new AgentProtocol.Heartbeat(List.of()),Void.class);
        post("/admin/card-agents/"+registered.id()+"/revoke",adminToken,Map.of(),200);
        var rejected=assertThrows(BackendChannel.BackendFailure.class,()->new TrustedConnection(new BackendChannel(base),credential).authenticate());
        assertEquals("AGENT_REVOKED",rejected.code);assertTrue(TrustedConnection.permanent(rejected));
    }
}

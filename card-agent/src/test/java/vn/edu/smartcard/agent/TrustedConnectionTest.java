package vn.edu.smartcard.agent;

import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class TrustedConnectionTest {
    HttpServer server;DeviceVault.Credential credential;KeyPair key;String nonce="N".repeat(43),expiry="2026-12-30T12:00:00Z",payload;AtomicInteger verifies=new AtomicInteger();int status=200;String error="AGENT_REVOKED";
    @BeforeEach void start()throws Exception{
        key=DeviceVault.newDeviceKey();String id=UUID.randomUUID().toString(),device=UUID.randomUUID().toString();
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);String base="http://127.0.0.1:"+server.getAddress().getPort()+"/agent/";
        credential=new DeviceVault.Credential(base,id,device,"Unit device",Base64.getEncoder().encodeToString(key.getPrivate().getEncoded()),Base64.getEncoder().encodeToString(key.getPublic().getEncoded()),"issuer.p12","issuer",null);
        payload="SMARTCARD-AGENT-AUTH-v1\n"+id+"\n"+device+"\n"+nonce+"\n"+expiry;
        var json=new ObjectMapper();
        server.createContext("/agent/auth/challenge",ex->{byte[] response=json.writeValueAsBytes(Map.of("nonce",nonce,"expiresAt",expiry,"payload",Base64.getEncoder().encodeToString(payload.getBytes(StandardCharsets.US_ASCII))));ex.sendResponseHeaders(200,response.length);ex.getResponseBody().write(response);ex.close();});
        server.createContext("/agent/auth/verify",ex->{
            try{var proof=json.readTree(ex.getRequestBody());Signature verifier=Signature.getInstance("SHA256withECDSA");verifier.initVerify(key.getPublic());verifier.update(payload.getBytes(StandardCharsets.US_ASCII));assertTrue(verifier.verify(Base64.getDecoder().decode(proof.path("signature").asText())));verifies.incrementAndGet();byte[] response=json.writeValueAsBytes(status==200?Map.of("id",id,"token","T".repeat(43),"expiresAt",expiry):Map.of("code",error));ex.sendResponseHeaders(status,response.length);ex.getResponseBody().write(response);ex.close();}catch(Exception e){throw new RuntimeException(e);}
        });server.start();
    }
    @AfterEach void stop(){server.stop(0);}
    @Test void freshAgentInstanceAuthenticatesWithSameDeviceKeyWithoutPairing()throws Exception{
        for(int i=0;i<2;i++){BackendChannel backend=new BackendChannel(credential.backend());assertEquals(credential.agentId(),new TrustedConnection(backend,credential).authenticate().id());}assertEquals(2,verifies.get());
    }
    @Test void unexpectedChallengeContextIsNeverSigned()throws Exception{
        payload="ARBITRARY_ISSUER_OR_CARD_OPERATION";assertThrows(GeneralSecurityException.class,()->new TrustedConnection(new BackendChannel(credential.backend()),credential).authenticate());assertEquals(0,verifies.get());
    }
    @Test void remoteErrorIsAllowlistedAndRevocationIsPermanent()throws Exception{
        status=401;var e=assertThrows(BackendChannel.BackendFailure.class,()->new TrustedConnection(new BackendChannel(credential.backend()),credential).authenticate());assertEquals("AGENT_REVOKED",e.code);assertTrue(TrustedConnection.permanent(e));
        error="secret-or-injected-text";var sanitized=assertThrows(BackendChannel.BackendFailure.class,()->new TrustedConnection(new BackendChannel(credential.backend()),credential).authenticate());assertEquals("BACKEND_REJECTED",sanitized.code);assertFalse(sanitized.getMessage().contains(error));
    }
    @Test void retriesAreBoundedAndOnlyExpiryIsRecoverable()throws Exception{
        assertFalse(TrustedConnection.permanent(new BackendChannel.BackendFailure(401,"AGENT_TOKEN_EXPIRED")));
        assertTrue(TrustedConnection.permanent(new BackendChannel.BackendFailure(401,"DEVICE_CREDENTIAL_EXPIRED")));
        for(int i=0;i<50;i++){long delay=TrustedConnection.delay(i);assertTrue(delay>=500 && delay<=30000);}
    }
    @Test void differentBackendConfigurationIsRejectedBeforeSendingCredentials(){
        assertThrows(IllegalArgumentException.class,()->new TrustedConnection(new BackendChannel("http://127.0.0.1:1/agent/"),credential));assertEquals(0,verifies.get());
    }
}

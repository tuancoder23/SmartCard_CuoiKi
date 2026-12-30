package vn.edu.smartcard.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

/** Real Agent JVM + DPAPI profile + HTTP outage/restart; never sends a card job/APDU. */
class TrustedRuntimeTest {
    @TempDir Path directory;
    final ObjectMapper json=new ObjectMapper();
    final String id=UUID.randomUUID().toString(),device=UUID.randomUUID().toString();
    final AtomicInteger authentications=new AtomicInteger(),heartbeats=new AtomicInteger();
    volatile String payload,nonce,expires,token;
    volatile boolean revoked;
    KeyPair key;
    HttpServer server;
    Process process;
    int port;
    void server()throws Exception{
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",port),0);port=server.getAddress().getPort();
        server.createContext("/agent/",ex->{
            try{
                String operation=ex.getRequestURI().getPath().substring("/agent/".length());
                Object response=Map.of();int status=200;
                switch(operation){
                    case "auth/challenge" -> {
                        if(revoked){status=401;response=Map.of("code","AGENT_REVOKED");break;}
                        byte[] random=new byte[32];new SecureRandom().nextBytes(random);nonce=Base64.getUrlEncoder().withoutPadding().encodeToString(random);expires=Instant.now().plusSeconds(30).toString();
                        payload="SMARTCARD-AGENT-AUTH-v1\n"+id+"\n"+device+"\n"+nonce+"\n"+expires;
                        response=Map.of("nonce",nonce,"payload",Base64.getEncoder().encodeToString(payload.getBytes(StandardCharsets.US_ASCII)),"expiresAt",expires);
                    }
                    case "auth/verify" -> {
                        var proof=json.readTree(ex.getRequestBody());Signature signature=Signature.getInstance("SHA256withECDSA");signature.initVerify(key.getPublic());signature.update(payload.getBytes(StandardCharsets.US_ASCII));
                        if(!nonce.equals(proof.path("nonce").asText()) || !signature.verify(Base64.getDecoder().decode(proof.path("signature").asText()))){status=401;response=Map.of("code","DEVICE_AUTH_INVALID");break;}
                        nonce=null;token=UUID.randomUUID().toString().replace("-","")+"T".repeat(11);authentications.incrementAndGet();response=Map.of("id",id,"token",token,"expiresAt",Instant.now().plusSeconds(300).toString());
                    }
                    case "heartbeat","claim" -> {
                        if(token==null || !("Bearer "+token).equals(ex.getRequestHeaders().getFirst("Authorization"))){status=401;response=Map.of("code","AGENT_TOKEN_EXPIRED");}
                        else if(operation.equals("heartbeat"))heartbeats.incrementAndGet();else response=null;
                    }
                    default -> {status=404;response=Map.of("code","NOT_FOUND");}
                }
                byte[] bytes=json.writeValueAsBytes(response);ex.sendResponseHeaders(status,bytes.length);ex.getResponseBody().write(bytes);
            }catch(Exception e){ex.sendResponseHeaders(500,-1);}finally{ex.close();}
        });server.start();
    }
    void await(BooleanSupplier condition)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
        while(System.nanoTime()<deadline){if(condition.getAsBoolean())return;if(process!=null && !process.isAlive())fail("Agent exited before expected event; inspect test-only runtime log");Thread.sleep(100);}
        fail("Timed out waiting for Agent lifecycle event");
    }
    Path log(){return directory.resolve("runtime.log");}
    void agent()throws Exception{
        String cp=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        var builder=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"-cp",cp,AgentMain.class.getName(),"--trusted","http://127.0.0.1:"+port+"/agent/");
        builder.environment().put("LOCALAPPDATA",directory.resolve("local").toString());builder.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log().toFile()));process=builder.start();
    }
    void stopAgent()throws Exception{if(process!=null && process.isAlive()){process.destroy();assertTrue(process.waitFor(10,TimeUnit.SECONDS));}process=null;}
    @Test void processRestartsAndBackendOutageReconnectWithoutPairingThenRevocationStopsIt()throws Exception{
        key=DeviceVault.newDeviceKey();server();char[] password=UUID.randomUUID().toString().toCharArray();Path issuer=directory.resolve("synthetic-issuer.p12");
        var keytool=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","keytool.exe").toString(),"-genkeypair","-keyalg","EC","-keysize","256","-dname","CN=TEST ONLY","-validity","1","-alias","issuer","-storetype","PKCS12","-keystore",issuer.toString(),"-storepass:env","TRUSTED_AGENT_TEST_STOREPASS","-noprompt");
        keytool.environment().put("TRUSTED_AGENT_TEST_STOREPASS",new String(password));keytool.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);Process generation=keytool.start();assertTrue(generation.waitFor(20,TimeUnit.SECONDS));assertEquals(0,generation.exitValue());
        Path profile=directory.resolve("local/SmartCard/TrustedAgent");
        try(var vault=new DeviceVault(profile)){vault.save(new DeviceVault.Credential("http://127.0.0.1:"+port+"/agent/",id,device,"Runtime TEST",Base64.getEncoder().encodeToString(key.getPrivate().getEncoded()),Base64.getEncoder().encodeToString(key.getPublic().getEncoded()),issuer.toString(),"issuer",password));}
        try{
            agent();await(()->heartbeats.get()>=1);
            server.stop(0);server=null;token=null;
            await(()->{try{return Files.readString(log()).contains("BACKEND_UNAVAILABLE_OR_READER_FAILURE");}catch(Exception e){return false;}});
            int before=heartbeats.get();server();await(()->heartbeats.get()>before && authentications.get()>=2);
            stopAgent();int previous=authentications.get();agent();await(()->authentications.get()>previous);
            revoked=true;token=null;assertTrue(process.waitFor(30,TimeUnit.SECONDS),"Revoked Agent must stop rather than retry forever");
            String output=Files.readString(log());assertTrue(output.contains("AGENT_REVOKED"));assertFalse(output.contains(new String(password)));assertFalse(output.contains(Base64.getEncoder().encodeToString(key.getPrivate().getEncoded())));
        }finally{stopAgent();if(server!=null)server.stop(0);Arrays.fill(password,'\0');}
    }
}

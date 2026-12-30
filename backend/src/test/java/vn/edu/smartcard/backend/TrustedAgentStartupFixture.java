package vn.edu.smartcard.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import vn.edu.smartcard.agent.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Test-only provisioning for the launcher. Never included in a runtime JAR. */
public final class TrustedAgentStartupFixture {
    public static void main(String[] args)throws Exception{
        if(!"true".equals(System.getenv("TRUSTED_AGENT_STARTUP_TEST")) || args.length!=2)throw new IllegalStateException("Explicit startup test opt-in required");
        String url=System.getenv("SPRING_DATASOURCE_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:8081/[a-zA-Z0-9_]+_test(\\?.*)?"))throw new IllegalStateException("Dedicated loopback:8081 _test schema required");
        Path expected=Path.of(".tools","trusted-startup-local").toAbsolutePath().normalize();
        if(!Path.of(System.getenv("LOCALAPPDATA")).toAbsolutePath().normalize().equals(expected))throw new IllegalStateException("Synthetic test profile required");
        if(!args[1].equals("http://127.0.0.1:18083/api/v1"))throw new IllegalStateException("Dedicated startup test Backend required");
        try(var db=DriverManager.getConnection(url,System.getenv("DB_USERNAME"),System.getenv("DB_PASSWORD"))){
            if(args[0].equals("online")){check(db,Files.readString(expected.resolve("agent-id.txt")).strip());return;}
            if(!args[0].equals("setup"))throw new IllegalArgumentException("Unsupported test fixture action");
            Files.createDirectories(expected);
            String username="trusted-startup-"+UUID.randomUUID().toString().substring(0,8),password=UUID.randomUUID()+"-"+UUID.randomUUID().toString().substring(0,16);
            try(var statement=db.prepareStatement("INSERT INTO admin_users(id,row_version,created_at,updated_at,username,password_hash,full_name,status) VALUES (?,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),?,?,?,'ACTIVE')")){
                statement.setString(1,UUID.randomUUID().toString());statement.setString(2,username);statement.setString(3,new BCryptPasswordEncoder().encode(password));statement.setString(4,"Trusted startup TEST ONLY");statement.executeUpdate();
            }
            ObjectMapper json=new ObjectMapper();HttpClient http=HttpClient.newHttpClient();
            var login=request(http,json,args[1]+"/admin/auth/login",null,Map.of("username",username,"password",password));
            var pairing=request(http,json,args[1]+"/admin/card-agents/pairings",login.path("token").asText(),Map.of());
            var key=DeviceVault.newDeviceKey();String device=UUID.randomUUID().toString();BackendChannel backend=new BackendChannel(args[1]+"/agent/");
            var registration=backend.post("register",Map.of("code",pairing.path("code").asText(),"deviceId",device,"name","STARTUP TEST ONLY","publicKey",Base64.getEncoder().encodeToString(key.getPublic().getEncoded())),TrustedConnection.Registered.class);
            char[] issuerPassword=UUID.randomUUID().toString().toCharArray();Path issuer=expected.resolve("synthetic-issuer-"+device+".p12");
            try{
                var builder=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","keytool.exe").toString(),"-genkeypair","-keyalg","EC","-keysize","256","-dname","CN=STARTUP TEST ONLY","-validity","1","-alias","issuer","-storetype","PKCS12","-keystore",issuer.toString(),"-storepass:env","TRUSTED_AGENT_TEST_STOREPASS","-noprompt");
                builder.environment().put("TRUSTED_AGENT_TEST_STOREPASS",new String(issuerPassword));builder.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);Process keytool=builder.start();
                if(!keytool.waitFor(20,TimeUnit.SECONDS) || keytool.exitValue()!=0)throw new IllegalStateException("Synthetic test issuer creation failed");
                try(var vault=new DeviceVault(DeviceVault.defaultDirectory())){vault.save(new DeviceVault.Credential(backend.endpoint(),registration.id(),device,"STARTUP TEST ONLY",Base64.getEncoder().encodeToString(key.getPrivate().getEncoded()),Base64.getEncoder().encodeToString(key.getPublic().getEncoded()),issuer.toString(),"issuer",issuerPassword));}
                Files.writeString(expected.resolve("agent-id.txt"),registration.id());
            }finally{Arrays.fill(issuerPassword,'\0');}
            System.out.println("PASS: synthetic Trusted Agent registered and saved with actual DPAPI. No card jobs created.");
        }
    }
    private static com.fasterxml.jackson.databind.JsonNode request(HttpClient http,ObjectMapper json,String url,String token,Object input)throws Exception{
        var builder=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).header("Content-Type","application/json");if(token!=null)builder.header("Authorization","Bearer "+token);
        var response=http.send(builder.POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(input))).build(),HttpResponse.BodyHandlers.ofByteArray());
        if(response.statusCode()!=200)throw new IllegalStateException("Test setup HTTP "+response.statusCode());return json.readTree(response.body());
    }
    private static void check(Connection db,String id)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
        while(System.nanoTime()<deadline){
            try(var statement=db.prepareStatement("SELECT COUNT(*) FROM card_agents WHERE id=? AND revoked_at IS NULL AND last_seen_at > UTC_TIMESTAMP(6) - INTERVAL 15 SECOND AND expires_at > UTC_TIMESTAMP(6)")){
                statement.setString(1,id);try(var result=statement.executeQuery()){result.next();if(result.getInt(1)==1){System.out.println("PASS: actual Backend received a recent Trusted Agent heartbeat.");return;}}
            }
            Thread.sleep(200);
        }
        throw new IllegalStateException("Trusted Agent heartbeat timed out");
    }
}

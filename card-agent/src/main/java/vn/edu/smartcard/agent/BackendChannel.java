package vn.edu.smartcard.agent;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import com.fasterxml.jackson.databind.*;
import java.util.Map;
import static vn.edu.smartcard.agent.AgentProtocol.*;

/** No inbound listener, CORS surface, arbitrary APDU route or private-key export. */
public final class BackendChannel {
    private final URI base;private final HttpClient http;private final ObjectMapper json=new ObjectMapper();private String token;
    public BackendChannel(String url){
        base=URI.create(url.endsWith("/")?url:url+"/");
        if(base.getUserInfo()!=null || base.getQuery()!=null || base.getFragment()!=null || !(base.getScheme().equals("https") || base.getScheme().equals("http") && (base.getHost().equals("127.0.0.1") || base.getHost().equals("localhost"))))throw new IllegalArgumentException("Backend requires HTTPS or explicit loopback HTTP");
        http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    public Paired pair(String code)throws Exception{Paired p=post("pair",Map.of("code",code),Paired.class);token=p.token();return p;}
    public void token(String value){token=value;}
    public String endpoint(){return base.toString();}
    public <T>T post(String path,Object body,Class<T> type)throws Exception{
        if(!path.matches("pair|register|auth/(challenge|verify)|claim|heartbeat|jobs/[a-f0-9-]{36}/(progress|complete)"))throw new IllegalArgumentException("Unsupported agent operation");
        var builder=HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(15)).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body)));
        if(token!=null)builder.header("Authorization","Bearer "+token);
        var response=http.send(builder.build(),HttpResponse.BodyHandlers.ofByteArray());
        if(response.statusCode()!=200){
            String code="BACKEND_REJECTED";
            try{String candidate=json.readTree(response.body()).path("code").asText();if(ERROR_CODES.contains(candidate))code=candidate;}catch(Exception ignored){}
            throw new BackendFailure(response.statusCode(),code);
        }
        if(type==Void.class || response.body().length==0)return null;return json.readValue(response.body(),type);
    }
    private static final java.util.Set<String> ERROR_CODES=java.util.Set.of("PAIRING_CODE_INVALID","PAIRING_CODE_EXPIRED","PAIRING_CODE_ALREADY_USED","ADMIN_SESSION_EXPIRED","AGENT_REVOKED","DEVICE_AUTH_INVALID","DEVICE_CREDENTIAL_EXPIRED","AGENT_TOKEN_EXPIRED","DEVICE_AUTH_RATE_LIMITED","DEVICE_ALREADY_REGISTERED","SESSION_INVALID","AGENT_INVALID");
    public static final class BackendFailure extends Exception {
        public final int status;public final String code;
        BackendFailure(int status){this(status,"BACKEND_REJECTED");}
        BackendFailure(int status,String code){super(code+" (HTTP "+status+")");this.status=status;this.code=code;}
    }
}

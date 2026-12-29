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
    public <T>T post(String path,Object body,Class<T> type)throws Exception{
        if(!path.matches("pair|claim|heartbeat|jobs/[a-f0-9-]{36}/(progress|complete)"))throw new IllegalArgumentException("Unsupported agent operation");
        var builder=HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(15)).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body)));
        if(token!=null)builder.header("Authorization","Bearer "+token);
        var response=http.send(builder.build(),HttpResponse.BodyHandlers.ofByteArray());
        if(response.statusCode()!=200)throw new BackendFailure(response.statusCode());
        if(type==Void.class || response.body().length==0)return null;return json.readValue(response.body(),type);
    }
    public static final class BackendFailure extends Exception {public final int status;BackendFailure(int status){super("Backend rejected agent operation (HTTP "+status+")");this.status=status;}}
}

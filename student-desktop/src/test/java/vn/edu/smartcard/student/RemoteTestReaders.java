package vn.edu.smartcard.student;
import vn.edu.smartcard.student.smartcard.CardReaders;
import vn.edu.smartcard.host.CardClient;
import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import javax.smartcardio.CardException;

/** Test transport only: loopback protected capability, exclusive lease, one shared Simulator. */
final class RemoteTestReaders implements CardReaders {
 private final String secret;private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();private final ObjectMapper json=new ObjectMapper();private long removal=-1;
 RemoteTestReaders(String secret){this.secret=secret;}
 JsonNode call(Map<String,?> input)throws Exception{byte[] body=json.writeValueAsBytes(input);try{var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:18768/test-only")).timeout(Duration.ofSeconds(10)).header("X-Test-Secret",secret).POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();var response=http.send(request,HttpResponse.BodyHandlers.ofByteArray());if(response.statusCode()!=200)throw new CardException("Test transport unavailable");return json.readTree(response.body());}finally{Arrays.fill(body,(byte)0);}}
 public List<Reader> readers()throws Exception{var data=call(Map.of("operation","readers"));return List.of(new Reader(data.path("reader").asText(),data.path("present").asBoolean()));}
 public boolean wasRemoved(String name)throws Exception{long current=call(Map.of("operation","readers")).path("removal").asLong();boolean changed=removal>=0&&removal!=current;removal=current;return changed;}
 public CardClient open(String name)throws Exception{var opened=call(Map.of("operation","open","reader",name));String lease=opened.path("lease").asText();removal=opened.path("removal").asLong();return new CardClient(command->{var response=call(Map.of("operation","apdu","lease",lease,"command",Base64.getEncoder().encodeToString(command)));return Base64.getDecoder().decode(response.path("response").asText());},()->call(Map.of("operation","close","lease",lease)));}
}

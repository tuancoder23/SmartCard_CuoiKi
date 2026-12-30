package vn.edu.smartcard.student;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import com.sun.net.httpserver.HttpServer;
import vn.edu.smartcard.student.api.BackendApi;
import vn.edu.smartcard.student.config.StudentConfig;
import vn.edu.smartcard.student.dto.ApiDtos.Proof;
import vn.edu.smartcard.student.model.StudentFailure;
import java.net.*;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

class BackendApiTest {
 @Test void adminPurposesAreRejectedBeforeAnyStudentHttpRequest(){reply(200,"{}");for(String purpose:java.util.List.of("BORROW_HANDOVER","RETURN_CONFIRMATION")){assertEquals("VALIDATION",assertThrows(StudentFailure.class,()->api.challenge("token",new vn.edu.smartcard.student.dto.ApiDtos.Intent(purpose,null,null,null,null,null,null))).code());assertEquals("VALIDATION",assertThrows(StudentFailure.class,()->api.commit("token",purpose,new Proof("challenge","signed"))).code());}assertEquals(0,received.get());}
 @Test void mutationServerFailureHasUnknownOutcomeAndIsNotRetried(){reply(502,"upstream failed after processing");assertEquals("OUTCOME_UNKNOWN",assertThrows(StudentFailure.class,()->api.commit("token","BORROW_REQUEST",new Proof("challenge","signed"))).code());assertEquals(1,received.get());}
 HttpServer server;BackendApi api;AtomicInteger received=new AtomicInteger();
 @BeforeEach void setup()throws Exception{server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);api=new BackendApi(config(URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/api")));}
 @AfterEach void close(){server.stop(0);}
 private StudentConfig config(URI url){return new StudentConfig(url,Duration.ofSeconds(1),Duration.ofMillis(100),Duration.ofSeconds(2));}
 private void reply(int status,String body){server.createContext("/api",ex->{received.incrementAndGet();ex.getRequestBody().readAllBytes();if(status==0){ex.close();return;}byte[] data=body.getBytes(java.nio.charset.StandardCharsets.UTF_8);ex.sendResponseHeaders(status,data.length);ex.getResponseBody().write(data);ex.close();});server.start();}
 @Test void lostMutationResponseIsUnknownAndNeverRetried(){reply(0,"");var failure=assertThrows(StudentFailure.class,()->api.commit("token","BORROW_REQUEST",new Proof("challenge","signed")));assertEquals("OUTCOME_UNKNOWN",failure.code());assertEquals(1,received.get());}
 @Test void unauthorizedIsSessionInvalid(){reply(401,"{\"code\":\"AUTHENTICATION_REQUIRED\"}");assertEquals("SESSION_INVALID",assertThrows(StudentFailure.class,()->api.actor("token")).code());}
 @Test void forbiddenResponseIsNotRenderedAsRawServerBody(){reply(403,"internal secret detail");var failure=assertThrows(StudentFailure.class,()->api.actor("token"));assertEquals("FORBIDDEN",failure.code());assertFalse(failure.getMessage().contains("secret"));}
 @Test void rawBackendErrorIsNeverExposed(){reply(500,"stacktrace token secret");assertEquals("BACKEND_ERROR",assertThrows(StudentFailure.class,()->api.actor("token")).code());}
 @Test void remotePlainHttpAndUrlCredentialsAreRejected(){assertThrows(IllegalArgumentException.class,()->config(URI.create("http://example.org/api/v1")));assertThrows(IllegalArgumentException.class,()->config(URI.create("https://user:secret@example.org/api/v1")));assertDoesNotThrow(()->config(URI.create("https://example.org/api/v1")));}
 @Test void queryEscapesUnicodeAndSeparators(){assertEquals("?search=Nguy%E1%BB%85n+%26+An",BackendApi.query(java.util.Map.of("search","Nguyễn & An")));}
}

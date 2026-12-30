package vn.edu.smartcard.agent;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

class PairingFlowTest {
 HttpServer server;BackendChannel channel;AtomicInteger requests=new AtomicInteger();List<String> notices=new ArrayList<>();int forcedStatus;
 final String expired="A".repeat(43),fresh="B".repeat(43),token="C".repeat(43);
 @BeforeEach void start()throws Exception{
  server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/agent/pair",ex->{requests.incrementAndGet();String value=new ObjectMapper().readTree(ex.getRequestBody()).path("code").asText();boolean valid=fresh.equals(value)&&forcedStatus==0;String response=valid?"{\"id\":\"agent\",\"token\":\""+token+"\",\"expiresAt\":\"2027-01-01T00:00:00Z\"}":"{\"code\":\"AGENT_PAIRING_INVALID\"}";byte[] bytes=response.getBytes(StandardCharsets.UTF_8);ex.sendResponseHeaders(forcedStatus>0?forcedStatus:(valid?200:401),bytes.length);ex.getResponseBody().write(bytes);ex.close();});server.start();
  channel=new BackendChannel("http://127.0.0.1:"+server.getAddress().getPort()+"/agent/");
 }
 @AfterEach void stop(){server.stop(0);}
 private PairingFlow.CodePrompt inputs(char[]... values){Deque<char[]> queue=new ArrayDeque<>(List.of(values));return ()->queue.pollFirst();}
 @Test void agentIdIsRejectedLocallyThenValidCodePairs()throws Exception{
  char[] id="deadbeef".toCharArray(),code=fresh.toCharArray();
  assertTrue(PairingFlow.pair(channel,inputs(id,code),notices::add));assertEquals(1,requests.get());assertTrue(notices.stream().anyMatch(m->m.contains("43")));assertArrayEquals(new char[id.length],id);assertArrayEquals(new char[code.length],code);
 }
 @Test void expiredCodeRequestsNewInputWithoutExiting()throws Exception{
  char[] old=expired.toCharArray(),next=fresh.toCharArray();assertTrue(PairingFlow.pair(channel,inputs(old,next),notices::add));assertEquals(2,requests.get());assertFalse(notices.isEmpty());assertTrue(notices.stream().noneMatch(n->n.contains(expired)||n.contains(fresh)||n.contains(token)));assertArrayEquals(new char[old.length],old);
 }
 @Test void clipboardBoundaryWhitespaceDoesNotInvalidateCode()throws Exception{
  char[] value=(" \t"+fresh+"\r\n").toCharArray();assertTrue(PairingFlow.pair(channel,inputs(value),notices::add));assertEquals(1,requests.get());assertArrayEquals(new char[value.length],value);
 }
 @Test void cancelDoesNotSendAnyRequest()throws Exception{assertFalse(PairingFlow.pair(channel,()->null,notices::add));assertEquals(0,requests.get());}
 @Test void backendFailureIsNotRetriedWithoutKnowingPairingOutcome()throws Exception{forcedStatus=503;char[] code=fresh.toCharArray();var failure=assertThrows(BackendChannel.BackendFailure.class,()->PairingFlow.pair(channel,inputs(code,fresh.toCharArray()),notices::add));assertEquals(503,failure.status);assertEquals(1,requests.get());assertArrayEquals(new char[code.length],code);}
}

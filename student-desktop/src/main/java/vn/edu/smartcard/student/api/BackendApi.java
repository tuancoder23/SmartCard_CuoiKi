package vn.edu.smartcard.student.api;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.type.TypeFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import vn.edu.smartcard.student.config.StudentConfig;
import vn.edu.smartcard.student.model.StudentFailure;
import vn.edu.smartcard.student.dto.ApiDtos.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

/** Single-shot requests. Unknown mutation outcomes are deliberately not retried. */
public final class BackendApi {
 private final StudentConfig config;private final HttpClient http;
 private final ObjectMapper json=new ObjectMapper().registerModule(new JavaTimeModule()).disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
 public BackendApi(StudentConfig config){this(config,HttpClient.newBuilder().connectTimeout(config.httpTimeout()).followRedirects(HttpClient.Redirect.NEVER).build());}
 public BackendApi(StudentConfig config,HttpClient http){this.config=config;this.http=http;}
 public <T>T get(String path,String token,Class<T> type){return exchange("GET",path,token,null,json.constructType(type),false);}
 public <T>T post(String path,String token,Object body,Class<T> type,boolean business){return exchange("POST",path,token,body,json.constructType(type),business);}
 public <T>Page<T> page(String path,String token,Class<T> element){return exchange("GET",path,token,null,json.getTypeFactory().constructParametricType(Page.class,element),false);}
 private <T>T exchange(String method,String path,String token,Object input,JavaType type,boolean business){
  if(!path.startsWith("/")||path.startsWith("//"))throw new IllegalArgumentException("Invalid relative API path");
  HttpRequest.Builder request=HttpRequest.newBuilder(URI.create(config.apiBase()+path)).timeout(config.httpTimeout()).header("Accept","application/json");if(token!=null)request.header("Authorization","Bearer "+token);
  try{if(method.equals("POST"))request.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(input)));else request.GET();
   HttpResponse<byte[]> response=http.send(request.build(),HttpResponse.BodyHandlers.ofByteArray());int status=response.statusCode();
   if(status<200||status>=300){String code="";try{code=json.readTree(response.body()).path("code").asText();}catch(Exception ignored){}
    if(status==401)throw new StudentFailure("SESSION_INVALID");if(status==403)throw new StudentFailure("FORBIDDEN");if(status==404)throw new StudentFailure("NOT_FOUND");if(status>=500)throw new StudentFailure(business?"OUTCOME_UNKNOWN":"BACKEND_ERROR");throw new StudentFailure(code.isBlank()?"VALIDATION":code);
   }
   if(type.getRawClass()==Void.class||response.body().length==0)return null;return json.readValue(response.body(),type);
  }catch(StudentFailure e){throw e;}catch(InterruptedException e){Thread.currentThread().interrupt();throw new StudentFailure(business?"OUTCOME_UNKNOWN":"NETWORK_ERROR");}catch(java.io.IOException e){throw new StudentFailure(business?"OUTCOME_UNKNOWN":"NETWORK_ERROR");}
 }
 public Challenge loginChallenge(String cardId){return post("/card/auth/challenge",null,Map.of("cardId",cardId),Challenge.class,false);}
 public Login login(Proof proof){return post("/card/auth/verify",null,proof,Login.class,true);}
 public Actor actor(String token){return get("/auth/me",token,Actor.class);}
 public Workspace workspace(String token){return get("/user/workspace",token,Workspace.class);}
 public void logout(String token){post("/auth/logout",token,null,Void.class,false);}
 public Challenge challenge(String token,Intent intent){return post("/user/transactions/challenge",token,intent,Challenge.class,false);}
 public Object commit(String token,String purpose,Proof proof){return switch(purpose){
  case "BORROW_REQUEST" -> post("/user/borrow-requests",token,proof,Request.class,true);
  case "RETURN_REQUEST" -> post("/user/return-requests",token,proof,Return.class,true);
  case "BORROW_HANDOVER","RETURN_CONFIRMATION" -> post("/user/transactions/"+proof.challengeId()+"/authorize",token,proof,Void.class,true);
  default -> throw new StudentFailure("VALIDATION");};}
 public static String query(Map<String,?> values){StringJoiner query=new StringJoiner("&","?","");values.forEach((key,value)->{if(value!=null&&!value.toString().isBlank())query.add(URLEncoder.encode(key,java.nio.charset.StandardCharsets.UTF_8)+"="+URLEncoder.encode(value.toString(),java.nio.charset.StandardCharsets.UTF_8));});return query.toString();}
}

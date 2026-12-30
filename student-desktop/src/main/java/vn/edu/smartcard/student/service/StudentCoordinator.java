package vn.edu.smartcard.student.service;

import vn.edu.smartcard.student.api.BackendApi;
import vn.edu.smartcard.student.auth.Pin6;
import vn.edu.smartcard.student.config.StudentConfig;
import vn.edu.smartcard.student.dto.ApiDtos.*;
import vn.edu.smartcard.student.model.StudentFailure;
import vn.edu.smartcard.student.session.SessionManager;
import vn.edu.smartcard.student.smartcard.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** All slow work runs off FX. Card operations additionally use their dedicated owner worker. */
public final class StudentCoordinator implements AutoCloseable {
 private final CardConnectionManager cards;private final BackendApi api;private final SessionManager sessions;private final Clock clock;private final StudentConfig config;
 private final ExecutorService business=vn.edu.smartcard.student.util.Workers.single("student-business");
 private final ExecutorService revoke=vn.edu.smartcard.student.util.Workers.single("student-session-revoke");
 private final ScheduledExecutorService polling=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"student-polling");t.setDaemon(true);return t;});
 private final AtomicBoolean busy=new AtomicBoolean();private final AtomicBoolean closed=new AtomicBoolean();private final AtomicBoolean pollingRead=new AtomicBoolean();
 public StudentCoordinator(CardConnectionManager cards,BackendApi api,SessionManager sessions,Clock clock,StudentConfig config){this.cards=cards;this.api=api;this.sessions=sessions;this.clock=clock;this.config=config;cards.onLoss(this::invalidate);}
 public SessionManager sessions(){return sessions;}
 public CompletableFuture<List<CardReaders.Reader>> readers(){return cards.readers();}
 public void onReadersChanged(java.util.function.Consumer<List<CardReaders.Reader>> listener){cards.onReadersChanged(listener);}
 public void start(){cards.startMonitoring(config.monitorInterval().toMillis());polling.scheduleWithFixedDelay(()->{
  if(closed.get()||sessions.snapshot().phase()!=SessionManager.Phase.AUTHENTICATED)return;
  try{var t=sessions.ticket();if(!clock.instant().isBefore(t.expiresAt())){invalidate("SESSION_INVALID");return;}if(!busy.get())pollWorkspace();}catch(StudentFailure ignored){}
 },config.pollingInterval().toMillis(),config.pollingInterval().toMillis(),TimeUnit.MILLISECONDS);}
 private interface Work<T>{T run()throws Exception;}
 private <T> CompletableFuture<T> work(long generation,Work<T> action){return work(generation,action,false);}
 private <T> CompletableFuture<T> work(long generation,Work<T> action,boolean transition){
  if(!busy.compareAndSet(false,true))return CompletableFuture.failedFuture(new StudentFailure("BUSY"));sessions.busy(generation,true);CompletableFuture<T> future=new CompletableFuture<>();
  try{business.execute(()->{T result=null;Throwable error=null;try{if(!sessions.current(generation))throw new StudentFailure("STALE_SESSION");result=action.run();if(!transition&&!sessions.current(generation))throw new StudentFailure("STALE_SESSION");}catch(Throwable e){Throwable cause=unwrap(e);error=cause;failed(generation,cause);
  }finally{busy.set(false);sessions.busy(sessions.generation(),false);}if(error==null)future.complete(result);else future.completeExceptionally(error);});}catch(RejectedExecutionException e){busy.set(false);sessions.busy(sessions.generation(),false);future.completeExceptionally(new StudentFailure("STALE_SESSION"));}return future;
 }
 private static Throwable unwrap(Throwable e){while((e instanceof ExecutionException||e instanceof CompletionException)&&e.getCause()!=null)e=e.getCause();return e;}
 private void failed(long generation,Throwable cause){
  synchronized(sessions){
   if(!sessions.current(generation))return;
   if(cause instanceof StudentFailure f){
    if(Set.of("SESSION_INVALID","FORBIDDEN","CARD_MISMATCH","OUTCOME_UNKNOWN").contains(f.code()))invalidate(f.code());
    else if(!f.code().equals("STALE_SESSION"))sessions.message(generation,f.getMessage());
   }else sessions.message(generation,new StudentFailure("NETWORK_ERROR").getMessage());
  }
 }
 /** Read polling shares the bounded business queue but does not toggle foreground controls.
  * A user action can queue behind one pending read; writes still use the original busy gate. */
 private <T>CompletableFuture<T> quietRead(long generation,Work<T> action){
  if(closed.get())return CompletableFuture.failedFuture(new StudentFailure("STALE_SESSION"));
  CompletableFuture<T> result=new CompletableFuture<>();
  try{business.execute(()->{
   try{if(!sessions.current(generation)||closed.get())throw new StudentFailure("STALE_SESSION");T value=action.run();if(!sessions.current(generation))throw new StudentFailure("STALE_SESSION");result.complete(value);}
   catch(Throwable e){Throwable cause=unwrap(e);failed(generation,cause);result.completeExceptionally(cause);}
  });}catch(RejectedExecutionException e){result.completeExceptionally(new StudentFailure("STALE_SESSION"));}
  return result;
 }
 private void pollWorkspace(){
  if(!pollingRead.compareAndSet(false,true))return;
  long g=sessions.generation();
  quietRead(g,()->{if(busy.get())return null;var ticket=sessions.ticket();Workspace workspace=api.workspace(ticket.token());ensure(g,ticket.cardGeneration());sessions.updated(g,workspace);return null;})
   .whenComplete((v,e)->pollingRead.set(false));
 }
 private <T>T card(long generation,CardConnectionManager.Operation<T> operation)throws Exception{return cards.execute(generation,operation).get();}
 private void ensure(long generation,long cg){if(!sessions.current(generation)||!cards.current(cg))throw new StudentFailure("STALE_SESSION");}
 public CompletableFuture<Void> connect(String reader){
  if(busy.get())return CompletableFuture.failedFuture(new StudentFailure("BUSY"));String old=sessions.tokenOrNull();long g=sessions.reset("Đang kết nối thẻ và kiểm tra Backend…");if(old!=null)revoke(old,g);cards.disconnect();
  return work(g,()->{CardProtocol.Identity identity=cards.connect(reader).get();long cg=cards.generation();ensure(g,cg);
   if(identity.status().lifecycle()==3)throw new StudentFailure("CARD_LOCKED");if(identity.status().tries()==0)throw new StudentFailure("PIN_BLOCKED",0);
   api.loginChallenge(identity.cardId());ensure(g,cg);sessions.attach(g,cg,identity);return null;});
 }
 public CompletableFuture<Void> login(byte[] pin){
  long g=sessions.generation(),cg=sessions.cardGeneration();if(sessions.snapshot().phase()!=SessionManager.Phase.PIN_REQUIRED){Pin6.wipe(pin);return CompletableFuture.failedFuture(new StudentFailure("AUTH_REQUIRED"));}
  CompletableFuture<Void> result=work(g,()->{Login issued=null;boolean installed=false;try{
    Pin6.validate(pin);boolean mustChange;
    try{mustChange=card(cg,c->c.verify(pin));}catch(Exception e){Throwable failure=unwrap(e);if(failure instanceof StudentFailure f&&(f.code().equals("PIN_INCORRECT")||f.code().equals("PIN_BLOCKED"))){var status=card(cg,CardProtocol::status);sessions.pinStatus(g,status,f.getMessage());}throw e;}finally{Pin6.wipe(pin);}
    ensure(g,cg);if(mustChange){sessions.firstChange(g);return null;}
    Challenge challenge=api.loginChallenge(sessions.snapshot().card().cardId());validateChallenge(challenge,"LOGIN",32);ensure(g,cg);byte[] signed=card(cg,c->c.login(Base64.getDecoder().decode(challenge.apduData())));
    try{issued=api.login(new Proof(challenge.challengeId(),Base64.getEncoder().encodeToString(signed)));}finally{Arrays.fill(signed,(byte)0);}
    ensure(g,cg);if(!"ROLE_USER".equals(issued.role()))throw new StudentFailure("FORBIDDEN");Actor actor=api.actor(issued.token());if(!"USER".equals(actor.principalType())||!issued.principalId().equals(actor.studentId()))throw new StudentFailure("FORBIDDEN");
    Workspace workspace=api.workspace(issued.token());CardProtocol.Identity identity=sessions.snapshot().card();if(!workspace.card().cardId().equals(identity.cardId())||!workspace.card().publicKeyFingerprint().equals(identity.fingerprint())||!workspace.profile().id().equals(actor.studentId()))throw new StudentFailure("CARD_MISMATCH");
    ensure(g,cg);CardProtocol.Personal personal=card(cg,CardProtocol::personal);installed=sessions.install(g,issued,personal,workspace);if(!installed)throw new StudentFailure("STALE_SESSION");return null;
   }finally{Pin6.wipe(pin);if(issued!=null&&!installed)revoke(issued.token(),g);}});
  result.whenComplete((v,e)->Pin6.wipe(pin));return result;
 }
 public CompletableFuture<Void> changePin(byte[] oldPin,byte[] next,byte[] confirm){
  long g=sessions.generation(),cg=sessions.cardGeneration();boolean first=sessions.snapshot().phase()==SessionManager.Phase.FIRST_CHANGE;
  CompletableFuture<Void> result=work(g,()->{try{Pin6.change(first?null:oldPin,next,confirm);ensure(g,cg);CardProtocol.Identity identity=sessions.snapshot().card();if(!first&&sessions.snapshot().phase()!=SessionManager.Phase.AUTHENTICATED)throw new StudentFailure("AUTH_REQUIRED");
   try{card(cg,c->{if(!first)c.verify(oldPin);c.change(next);return null;});}catch(Exception e){Throwable failure=unwrap(e);if(failure instanceof StudentFailure f && !f.code().equals("CARD_REMOVED")){if(Set.of("PIN_INCORRECT","PIN_BLOCKED").contains(f.code()))invalidate(f);throw e;}invalidate("CHANGE_OUTCOME_UNKNOWN");throw new StudentFailure("CHANGE_OUTCOME_UNKNOWN");}
   ensure(g,cg);String token=sessions.tokenOrNull();long after=sessions.pinChanged(g,identity,cg);if(token!=null)revoke(token,after);return null;
  }finally{Pin6.wipe(oldPin,next,confirm);}},true);result.whenComplete((v,e)->Pin6.wipe(oldPin,next,confirm));return result;
 }
 public CompletableFuture<SessionManager.Pending> prepare(Intent intent,String summary){long g=sessions.generation();return work(g,()->{
  SessionManager.Ticket ticket=sessions.ticket();ensure(g,ticket.cardGeneration());if(sessions.snapshot().pending()!=null)throw new StudentFailure("BUSY");Challenge challenge=api.challenge(ticket.token(),intent);validateChallenge(challenge,intent.purpose(),65);ensure(g,ticket.cardGeneration());
  SessionManager.Pending pending=new SessionManager.Pending(challenge,intent,summary);sessions.pending(g,pending);return pending;});}
 public CompletableFuture<Void> authorize(byte[] pin){long g=sessions.generation();SessionManager.Pending pending=sessions.snapshot().pending();
  if(pending==null){Pin6.wipe(pin);return CompletableFuture.failedFuture(new StudentFailure("VALIDATION"));}
  CompletableFuture<Void> result=work(g,()->{try{var ticket=sessions.ticket();validateChallenge(pending.challenge(),pending.intent().purpose(),65);Pin6.validate(pin);ensure(g,ticket.cardGeneration());
    byte[] signature;try{signature=card(ticket.cardGeneration(),c->{if(c.verify(pin))throw new StudentFailure("FIRST_CHANGE_REQUIRED");return c.transaction(Base64.getDecoder().decode(pending.challenge().apduData()));});}finally{Pin6.wipe(pin);}
    ensure(g,ticket.cardGeneration());try{api.commit(ticket.token(),pending.intent().purpose(),new Proof(pending.challenge().challengeId(),Base64.getEncoder().encodeToString(signature)));}finally{Arrays.fill(signature,(byte)0);}
    ensure(g,ticket.cardGeneration());sessions.pending(g,null);sessions.message(g,Set.of("BORROW_HANDOVER","RETURN_CONFIRMATION").contains(pending.intent().purpose())?"Đã xác thực giao dịch; đang chờ Admin kiểm tra và xác nhận bàn giao thực tế. Bằng chứng hết hạn: "+pending.challenge().expiresAt():"Backend đã tiếp nhận yêu cầu có chữ ký Smart Card.");Workspace workspace=api.workspace(ticket.token());ensure(g,ticket.cardGeneration());sessions.updated(g,workspace);return null;
   }catch(Exception e){Throwable failure=unwrap(e);if(failure instanceof StudentFailure f&&(f.code().equals("PIN_INCORRECT")||f.code().equals("PIN_BLOCKED")))invalidate(f);if(sessions.current(g))sessions.pending(g,null);throw e;}finally{Pin6.wipe(pin);}});result.whenComplete((v,e)->Pin6.wipe(pin));return result;
 }
 public void cancelPending(){sessions.pending(sessions.generation(),null);}
 public <T>CompletableFuture<Page<T>> backgroundPage(String resource,Map<String,?> filters,Class<T> type){long g=sessions.generation();return quietRead(g,()->{var ticket=sessions.ticket();Page<T> page=api.page("/user/views/"+resource+BackendApi.query(filters),ticket.token(),type);ensure(g,ticket.cardGeneration());return page;});}
 private void validateChallenge(Challenge challenge,String purpose,int length){try{if(!purpose.equals(challenge.purpose())||Base64.getDecoder().decode(challenge.apduData()).length!=length)throw new StudentFailure("CHALLENGE_PURPOSE_MISMATCH");if(!clock.instant().isBefore(challenge.expiresAt()))throw new StudentFailure("CHALLENGE_EXPIRED");}catch(IllegalArgumentException e){throw new StudentFailure("CHALLENGE_CONTEXT_INVALID");}}
 public CompletableFuture<Void> refresh(){long g=sessions.generation();return work(g,()->{var t=sessions.ticket();Workspace workspace=api.workspace(t.token());ensure(g,t.cardGeneration());sessions.updated(g,workspace);return null;});}
 public <T>CompletableFuture<Page<T>> page(String resource,Map<String,?> filters,Class<T> type){long g=sessions.generation();return work(g,()->{var t=sessions.ticket();Page<T> page=api.page("/user/views/"+resource+BackendApi.query(filters),t.token(),type);ensure(g,t.cardGeneration());return page;});}
 public CompletableFuture<Eligibility> eligible(String equipmentId){long g=sessions.generation();return work(g,()->{var t=sessions.ticket();return api.get("/user/borrow-eligibility"+BackendApi.query(Map.of("equipmentId",equipmentId)),t.token(),Eligibility.class);});}
 public CompletableFuture<Void> cancelRequest(String id){long g=sessions.generation();return work(g,()->{var t=sessions.ticket();api.post("/user/borrow-requests/"+id+"/cancel",t.token(),null,Request.class,true);ensure(g,t.cardGeneration());sessions.message(g,"Đã hủy yêu cầu theo kết quả Backend.");return null;});}
 public void logout(){invalidate("AUTH_REQUIRED");}
 public void invalidate(String code){invalidate(new StudentFailure(code));}
 private void invalidate(StudentFailure failure){String token=sessions.tokenOrNull();long g=sessions.reset(failure.getMessage());cards.disconnect();if(token!=null)revoke(token,g);}
 private void revoke(String token,long g){try{revoke.execute(()->{try{api.logout(token);}catch(Exception e){sessions.message(g,"Ứng dụng đã khóa và xóa dữ liệu cục bộ. Chưa xác nhận thu hồi phiên Backend do mất kết nối; phiên máy chủ còn hiệu lực theo TTL.");}});}catch(RejectedExecutionException ignored){}}
 @Override public void close(){if(!closed.compareAndSet(false,true))return;logout();polling.shutdownNow();cards.close();
  // A pending login may still yield a token. Drain its cleanup before stopping
  // the revocation producer; one business operation is admitted at a time.
  business.execute(revoke::shutdown);business.shutdown();
 }
 public void shutdown(Duration maximum){close();long deadline=System.nanoTime()+maximum.toNanos();cards.awaitClosed(Math.max(1,maximum.toMillis()));try{business.awaitTermination(Math.max(1,TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime())),TimeUnit.MILLISECONDS);revoke.awaitTermination(Math.max(1,TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime())),TimeUnit.MILLISECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
}

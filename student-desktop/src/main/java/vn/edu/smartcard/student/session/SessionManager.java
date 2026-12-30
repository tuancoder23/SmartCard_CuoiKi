package vn.edu.smartcard.student.session;
import vn.edu.smartcard.student.dto.ApiDtos.*;
import vn.edu.smartcard.student.smartcard.CardProtocol;
import vn.edu.smartcard.student.model.StudentFailure;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Sensitive state is memory-only. A generation invalidates every previously captured callback. */
public final class SessionManager {
 public enum Phase{WAITING,PIN_REQUIRED,FIRST_CHANGE,AUTHENTICATED}
 public record Snapshot(long generation,Phase phase,CardProtocol.Identity card,CardProtocol.Personal personal,Workspace workspace,boolean busy,String message,Pending pending){@Override public String toString(){return "Snapshot[generation="+generation+",phase="+phase+"]";}}
 public record Pending(Challenge challenge,Intent intent,String summary){@Override public String toString(){return "Pending[redacted]";}}
 public record Ticket(long generation,long cardGeneration,String token,CardProtocol.Identity card,Instant expiresAt){@Override public String toString(){return "Ticket[redacted]";}}
 private final List<Consumer<Snapshot>> listeners=new CopyOnWriteArrayList<>();
 private long generation;private long cardGeneration;private Phase phase=Phase.WAITING;private CardProtocol.Identity identity;private CardProtocol.Personal personal;private Workspace workspace;private boolean busy;private String message="Kết nối đầu đọc và chọn thẻ để bắt đầu.";private Login login;private Pending pending;
 public void listen(Consumer<Snapshot> listener){listeners.add(listener);listener.accept(snapshot());}
 public synchronized Snapshot snapshot(){return new Snapshot(generation,phase,identity,personal,workspace,busy,message,pending);}
 private void publish(){Snapshot state=snapshot();listeners.forEach(l->l.accept(state));}
 public synchronized long generation(){return generation;}
 public synchronized boolean current(long value){return generation==value;}
 public synchronized long reset(String text){if(personal!=null)personal.clear();generation++;login=null;identity=null;personal=null;workspace=null;pending=null;phase=Phase.WAITING;busy=false;message=text;publish();return generation;}
 public synchronized void attach(long expected,long cardGeneration,CardProtocol.Identity card){check(expected);this.cardGeneration=cardGeneration;identity=card;phase=Phase.PIN_REQUIRED;message=card.status().mustChangePin()?"Thẻ mới dùng PIN mặc định 123456. Cần đổi PIN lần đầu.":"Nhập PIN hiện tại gồm 6 chữ số để đăng nhập.";publish();}
 public synchronized void firstChange(long expected){check(expected);phase=Phase.FIRST_CHANGE;message="Đã xác thực PIN mặc định. Hãy đặt PIN mới; sau đó phải đăng nhập lại.";publish();}
 public synchronized boolean install(long expected,Login session,CardProtocol.Personal data,Workspace workspace){if(generation!=expected||identity==null){data.clear();return false;}login=session;personal=data;this.workspace=workspace;phase=Phase.AUTHENTICATED;message="Đã đăng nhập bằng chữ ký Smart Card.";pending=null;publish();return true;}
 public synchronized Ticket ticket(){if(login==null||phase!=Phase.AUTHENTICATED||identity==null)throw new StudentFailure("AUTH_REQUIRED");return new Ticket(generation,cardGeneration,login.token(),identity,login.expiresAt());}
 public synchronized String tokenOrNull(){return login==null?null:login.token();}
 public synchronized long cardGeneration(){return cardGeneration;}
 public synchronized void updated(long expected,Workspace value){check(expected);workspace=value;publish();}
 public synchronized void pending(long expected,Pending value){check(expected);pending=value;publish();}
 public synchronized void message(long expected,String text){if(generation==expected){message=text;publish();}}
 public synchronized void busy(long expected,boolean value){if(generation==expected){busy=value;publish();}}
 public synchronized void pinStatus(long expected,CardProtocol.Status status,String text){check(expected);if(identity!=null)identity=new CardProtocol.Identity(identity.cardId(),identity.fingerprint(),status);message=text;publish();}
 public synchronized long pinChanged(long expected,CardProtocol.Identity card,long cg){check(expected);reset("Đổi PIN thành công. Hãy nhập lại PIN mới để đăng nhập; ứng dụng không tự đăng nhập hộ.");identity=new CardProtocol.Identity(card.cardId(),card.fingerprint(),new CardProtocol.Status(2,false,3,false));cardGeneration=cg;phase=Phase.PIN_REQUIRED;publish();return generation;}
 private void check(long expected){if(generation!=expected)throw new StudentFailure("STALE_SESSION");}
}

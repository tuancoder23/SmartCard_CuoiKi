package vn.edu.smartcard.student.smartcard;

import vn.edu.smartcard.student.model.StudentFailure;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;

/** Exclusive access is acquired, used and released on exactly one owning thread. */
public final class CardConnectionManager implements AutoCloseable {
    @FunctionalInterface public interface Operation<T>{T apply(CardProtocol card)throws Exception;}
    private final CardReaders readers;
    private final ExecutorService worker=vn.edu.smartcard.student.util.Workers.single("student-card-owner");
    private final ExecutorService monitor=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"student-card-monitor");t.setDaemon(true);return t;});
    private final AtomicLong generation=new AtomicLong();private final AtomicBoolean closed=new AtomicBoolean();
    private final AtomicBoolean keepAliveQueued=new AtomicBoolean();private volatile long lastCardUse;
    private volatile String readerName;private volatile CardProtocol.Identity identity;private volatile Consumer<String> onLoss=reason->{};private volatile Consumer<List<CardReaders.Reader>> onReaders=readers->{};
    private CardProtocol connection;
    public CardConnectionManager(CardReaders readers){this.readers=readers;}
    public long generation(){return generation.get();}
    public CardProtocol.Identity identity(){return identity;}
    public boolean current(long expected){return !closed.get()&&expected==generation.get()&&identity!=null;}
    public void onLoss(Consumer<String> listener){onLoss=listener;}
    public void onReadersChanged(Consumer<List<CardReaders.Reader>> listener){onReaders=listener;}
    public CompletableFuture<List<CardReaders.Reader>> readers(){return submit(()->readers.readers());}
    public CompletableFuture<CardProtocol.Identity> connect(String name){
        disconnect();long expected=generation.get();readerName=name;
        return submit(()->{
            requireGeneration(expected);List<CardReaders.Reader> available=readers.readers();if(available.stream().noneMatch(r->r.name().equals(name)))throw new StudentFailure("NO_READER");if(available.stream().noneMatch(r->r.name().equals(name)&&r.present()))throw new StudentFailure("CARD_ABSENT");
            CardProtocol candidate=null;
            try{candidate=new CardProtocol(readers.open(name));CardProtocol.Identity found=candidate.connect();requireGeneration(expected);connection=candidate;identity=found;lastCardUse=System.nanoTime();candidate=null;return found;}
            catch(javax.smartcardio.CardException e){throw new StudentFailure("READER_BUSY");}
            finally{if(candidate!=null)try{candidate.close();}catch(Exception ignored){}}
        });
    }
    public <T> CompletableFuture<T> execute(long expected,Operation<T> operation){return submit(()->{requireGeneration(expected);if(connection==null||identity==null)throw new StudentFailure("CARD_ABSENT");try{T result=operation.apply(connection);if(!current(expected)){if(result instanceof CardProtocol.Personal p)p.clear();throw new StudentFailure("STALE_SESSION");}return result;}catch(javax.smartcardio.CardException e){lose("CARD_REMOVED");throw new StudentFailure("CARD_REMOVED");}finally{lastCardUse=System.nanoTime();}});}
    private <T> CompletableFuture<T> submit(Callable<T> task){CompletableFuture<T> result=new CompletableFuture<>();if(closed.get()){result.completeExceptionally(new StudentFailure("STALE_SESSION"));return result;}try{worker.execute(()->{try{if(closed.get())throw new StudentFailure("STALE_SESSION");result.complete(task.call());}catch(Throwable error){result.completeExceptionally(error);}finally{if(closed.get()||identity==null)release();}});}catch(RejectedExecutionException e){result.completeExceptionally(new StudentFailure("STALE_SESSION"));}return result;}
    private void requireGeneration(long expected){if(closed.get()||generation.get()!=expected)throw new StudentFailure("STALE_SESSION");}
    public void startMonitoring(long intervalMillis){monitor.execute(()->{
        List<CardReaders.Reader> previous=List.of();while(!closed.get())try{
            // Bound the wait independently of the configured discovery interval so
            // the owner can send status before Windows' exclusive idle deadline.
            readers.waitForChange(Math.min(intervalMillis,1000));
            String selected=readerName;long observed=generation.get();List<CardReaders.Reader> available=readers.readers();
            if(!previous.equals(available)){previous=List.copyOf(available);onReaders.accept(previous);}
            if(selected!=null&&identity!=null){boolean present=available.stream().anyMatch(r->r.name().equals(selected)&&r.present());boolean removed=!present||readers.wasRemoved(selected);if(removed&&generation.get()==observed&&selected.equals(readerName))lose("CARD_REMOVED");}
            // Windows resets an exclusive transaction after 5 idle seconds. Keep it alive
            // with status only, on the owner queue, never VERIFY/CHANGE or a parallel APDU.
            if(identity!=null&&System.nanoTime()-lastCardUse>=TimeUnit.SECONDS.toNanos(2)&&keepAliveQueued.compareAndSet(false,true)){
                long expected=generation.get();execute(expected,CardProtocol::status).whenComplete((status,error)->{keepAliveQueued.set(false);if(error!=null&&current(expected))lose("CARD_REMOVED");});
            }
        }catch(InterruptedException e){Thread.currentThread().interrupt();break;}catch(Exception e){if(identity!=null)lose("CARD_REMOVED");try{Thread.sleep(intervalMillis);}catch(InterruptedException stopped){Thread.currentThread().interrupt();break;}}
    });}
    private void lose(String code){if(identity==null)return;disconnect();onLoss.accept(code);}
    public void disconnect(){generation.incrementAndGet();identity=null;readerName=null;if(!closed.get())queueRelease();}
    private void queueRelease(){try{worker.execute(this::release);}catch(RejectedExecutionException ignored){/* Running/queued tasks release in their finally block. */}}
    private void release(){CardProtocol old=connection;connection=null;if(old!=null)try{old.close();}catch(Exception ignored){/* Local invalidation does not claim an APDU completed. */}}
    @Override public void close(){if(!closed.compareAndSet(false,true))return;generation.incrementAndGet();identity=null;readerName=null;monitor.shutdownNow();queueRelease();worker.shutdown();}
    public void awaitClosed(long millis){try{worker.awaitTermination(millis,TimeUnit.MILLISECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
}

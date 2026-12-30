package vn.edu.smartcard.student.util;
import java.util.concurrent.*;
/** A finite queue prevents stalled I/O from accumulating unbounded work. */
public final class Workers {
 private Workers(){}
 public static ExecutorService single(String name){return new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(32),r->{Thread t=new Thread(r,name);t.setDaemon(true);return t;},new ThreadPoolExecutor.AbortPolicy());}
}

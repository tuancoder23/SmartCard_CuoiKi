package vn.edu.smartcard.student.smartcard;
import vn.edu.smartcard.host.CardClient;
import javax.smartcardio.*;
import java.util.*;

/** Only seam substituted by test transports. Production always constructs Pcsc. */
public interface CardReaders {
    record Reader(String name,boolean present){}
    List<Reader> readers() throws Exception;
    CardClient open(String name) throws Exception;
    default void waitForChange(long millis)throws Exception{Thread.sleep(millis);}
    default boolean wasRemoved(String name)throws Exception{return false;}
    final class Pcsc implements CardReaders {
        private volatile CardTerminals terminals;
        private synchronized CardTerminals terminals(){if(terminals==null)terminals=TerminalFactory.getDefault().terminals();return terminals;}
        public List<Reader> readers()throws Exception{List<Reader> result=new ArrayList<>();for(CardTerminal t:terminals().list())result.add(new Reader(t.getName(),t.isCardPresent()));return List.copyOf(result);}
        public CardClient open(String name)throws Exception{return CardClient.pcsc(name);}
        public void waitForChange(long millis)throws Exception{terminals().waitForChange(millis);}
        public boolean wasRemoved(String name)throws Exception{return terminals().list(CardTerminals.State.CARD_REMOVAL).stream().anyMatch(t->t.getName().equals(name));}
    }
}

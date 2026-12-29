package vn.edu.smartcard.agent;
import java.util.List;
import javax.smartcardio.*;
import vn.edu.smartcard.host.CardClient;
import static vn.edu.smartcard.agent.AgentProtocol.*;
public interface CardReaders {
    List<Reader> list() throws Exception;
    CardClient open(String name) throws Exception;
    final class Pcsc implements CardReaders {
        public List<Reader> list()throws Exception{var result=new java.util.ArrayList<Reader>();for(CardTerminal t:TerminalFactory.getDefault().terminals().list())result.add(new Reader(t.getName(),t.isCardPresent()));return result;}
        public CardClient open(String name)throws Exception{
            var terminals=TerminalFactory.getDefault().terminals().list();
            for(int i=0;i<terminals.size();i++)if(terminals.get(i).getName().equals(name)){if(!terminals.get(i).isCardPresent())throw new CardWorker.Failure("CARD_ABSENT");return CardClient.pcsc(name);}
            throw new CardWorker.Failure("NO_READER");
        }
    }
}

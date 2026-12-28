package vn.edu.smartcard.host;
import javax.smartcardio.*;
/** Read-only default: reader listing, SELECT, status. No automatic issuance of physical cards. */
public final class PcscRunner {
    public static void main(String[] args) throws Exception {
        if(args.length==0) { for(CardTerminal t:TerminalFactory.getDefault().terminals().list())System.out.println(t.getName());return; }
        try(CardClient client=CardClient.pcsc(Integer.parseInt(args[0]))) {
            CardClient.requireSuccess(client.select());
            ResponseAPDU r=client.send(0x10,new byte[0]);CardClient.requireSuccess(r);
            byte[] b=r.getData();System.out.printf("state=%d mustChangePin=%d tries=%d authenticated=%d%n",b[0],b[1],b[2],b[3]);
        }
    }
}

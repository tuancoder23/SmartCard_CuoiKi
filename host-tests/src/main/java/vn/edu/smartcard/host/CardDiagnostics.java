package vn.edu.smartcard.host;

import javax.smartcardio.*;
import java.util.HexFormat;

/** Read-only diagnostics. Status explicitly selects the Applet; no VERIFY or management mutation. */
public final class CardDiagnostics {
    private CardDiagnostics() {}
    public static void main(String[] args) throws Exception {
        if(args.length!=0 && (args.length!=2 || !args[0].equals("--status")))
            throw new IllegalArgumentException("Usage: CardDiagnostics [--status readerName]");
        java.util.List<CardTerminal> terminals=TerminalFactory.getDefault().terminals().list();
        if(terminals.isEmpty())System.out.println("NO_READER");
        for(CardTerminal terminal:terminals)System.out.println(terminal.getName()+" | present="+terminal.isCardPresent());
        if(args.length==0)return;
        try(CardClient card=CardClient.pcsc(args[1])){
            ResponseAPDU selected=card.select();
            System.out.printf("SELECT SW=%04X%n",selected.getSW());
            if(selected.getSW()!=0x9000)throw new IllegalStateException("WRONG_APPLET");
            ResponseAPDU status=card.send(0x10,new byte[0]);
            System.out.printf("GET_CARD_STATUS SW=%04X data=%s%n",status.getSW(),HexFormat.of().formatHex(status.getData()));
            if(status.getSW()!=0x9000 || status.getData().length!=4)throw new IllegalStateException("WRONG_STATUS_CONTRACT");
        }
    }
}

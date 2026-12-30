package vn.edu.smartcard.agent;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.Arrays;

public final class AgentMain {
    public static void main(String[] args)throws Exception{
        if(args.length>0 && args[0].startsWith("--")){TrustedAgentMain.main(args);return;}
        if(args.length!=3)throw new IllegalArgumentException("Usage: java -jar card-agent.jar backendAgentUrl issuer.p12 alias");
        Console console=System.console();if(console==null)throw new IllegalStateException("Interactive terminal required for private local PIN and keystore entry");
        char[] password=console.readPassword("Mat khau Issuer PKCS12: ");PrivateKey issuer;
        try{KeyStore store=KeyStore.getInstance("PKCS12");try(InputStream in=Files.newInputStream(Path.of(args[1]))){store.load(in,password);}issuer=(PrivateKey)store.getKey(args[2],password);if(!(issuer instanceof java.security.interfaces.ECPrivateKey ec) || ec.getParams().getOrder().bitLength()!=256)throw new IllegalArgumentException("Existing P-256 issuer key required; no key is generated");}
        finally{Arrays.fill(password,'\0');}
        BackendChannel channel=new BackendChannel(args[0]);
        if(!PairingFlow.pair(channel,()->console.readPassword("Ma ghep doi 43 ky tu tu Website (khong phai ID Agent): "),m->console.printf("%s%n",m)))return;
        CardReaders readers=new CardReaders.Pcsc();
        CardWorker.PinPrompt prompt=()->{char[] chars=console.readPassword("Sinh vien nhap PIN rieng tai day (6 chu so): ");try{byte[] result=new byte[chars.length];for(int i=0;i<chars.length;i++){if(chars[i]<'0'||chars[i]>'9')throw new CardWorker.Failure("HOLDER_PIN_REJECTED");result[i]=(byte)chars[i];}return result;}finally{Arrays.fill(chars,'\0');}};
        CardWorker worker=new CardWorker(readers,issuer,prompt,Path.of(".tools","agent-receipts"));AgentLoop loop=new AgentLoop(channel,readers,worker);
        console.printf("Agent da ghep doi. Khong co HTTP listener. Ctrl+C de dung.%n");
        while(!Thread.currentThread().isInterrupted()){
            try{loop.once();}catch(BackendChannel.BackendFailure e){if(e.status==401 || e.status==403){console.printf("Phien Agent het hieu luc. Hay ghep doi lai.%n");break;}console.printf("Backend tu choi thao tac; kiem tra trang thai tren Website.%n");}
            catch(Exception e){console.printf("Mat ket noi hoac loi reader. Khong tu lap lai thao tac ghi; doi soat tren Website.%n");}
            Thread.sleep(2000);
        }
    }
}

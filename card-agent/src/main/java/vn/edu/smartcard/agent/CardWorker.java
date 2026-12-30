package vn.edu.smartcard.agent;

import vn.edu.smartcard.host.*;
import javax.smartcardio.ResponseAPDU;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.*;
import static vn.edu.smartcard.agent.AgentProtocol.*;

/** One connection per write. PIN entry occurs without a lease; identity is checked again before writing. */
public final class CardWorker {
    @FunctionalInterface public interface ProgressSink {void report(Progress progress)throws Exception;}
    @FunctionalInterface public interface PinPrompt {byte[] read()throws Exception;}
    private final CardReaders readers;private final PrivateKey issuer;private final PinPrompt prompt;private final Path receipts;
    private final ReentrantLock exclusive=new ReentrantLock();
    public CardWorker(CardReaders readers,PrivateKey issuer,PinPrompt prompt,Path receipts){this.readers=readers;this.issuer=issuer;this.prompt=prompt;this.receipts=receipts;}
    public static final class Failure extends Exception {public final String code;public Failure(String code){super(code);this.code=code;}}
    private static byte[] ok(ResponseAPDU response)throws Failure{if(response.getSW()!=0x9000)throw new Failure("APDU_FAILED");return response.getData();}
    private static String fingerprint(PublicKey key)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getEncoded()));}
    private static void report(CardClient client,ProgressSink sink,Progress progress)throws Exception{
        // HTTP can take longer than Windows' five-second exclusive idle limit.
        // Only the original owner sends APDUs; the helper performs this one report.
        FutureTask<Void> pending=new FutureTask<>(()->{sink.report(progress);return null;});
        Thread io=new Thread(pending,"agent-progress-http");io.setDaemon(true);io.start();
        try{for(;;)try{pending.get(1,TimeUnit.SECONDS);return;}catch(TimeoutException waiting){ok(client.send(0x10,new byte[0]));}
        catch(ExecutionException failure){if(failure.getCause() instanceof Exception e)throw e;if(failure.getCause() instanceof Error e)throw e;throw failure;}}
        finally{pending.cancel(true);}
    }
    private void receipt(Claim job,String label,String fp,String key)throws Exception{
        Files.createDirectories(receipts);
        if(!job.id().matches("[a-f0-9-]{36}"))throw new Failure("AGENT_FAILURE");
        // Public metadata only. Tokens, operation nonces and PINs never go to disk.
        Path temp=Files.createTempFile(receipts,"receipt-",".tmp"),target=receipts.resolve(job.id()+".receipt");
        Files.writeString(temp,label+"\n"+fp+"\n"+key+"\n",StandardCharsets.US_ASCII);
        try{Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}
    }
    public Result execute(Claim job,ProgressSink progress)throws Exception{
        if(!Set.of("INSPECT","ISSUE","RECONCILE_ISSUANCE","LOCK_CHIP","UNLOCK_CHIP","SYNC_PROFILE").contains(job.operation()))throw new Failure("AGENT_FAILURE");
        if(!exclusive.tryLock())throw new Failure("AGENT_FAILURE");
        String label=null,key=null;byte[] status=null,holderPin=null;
        try{
        if(job.operation().equals("SYNC_PROFILE")){
            // Inspect and release before waiting for a human. No write/VERIFY has
            // started; the new connection below rechecks card ID and fingerprint.
            try(CardClient preflight=readers.open(job.reader())){
                if(preflight.select().getSW()!=0x9000)throw new Failure("WRONG_APPLET");
                byte[] initial=ok(preflight.send(0x10,new byte[0]));
                if(initial.length!=4)throw new Failure("WRONG_APPLET");
                if(initial[0]!=2 || initial[1]!=0)throw new Failure("FIRST_PIN_CHANGE_REQUIRED");
                String id=new String(ok(preflight.send(0x11,new byte[0])),StandardCharsets.US_ASCII);
                if(!Objects.equals(id,job.cardLabel()) || !Objects.equals(job.expectedFingerprint(),fingerprint(preflight.cardPublicKey())))throw new Failure("CARD_MISMATCH");
            }
            progress.report(new Progress(job.nonce(),"WAITING_FOR_HOLDER_PIN",job.cardLabel(),null));
            holderPin=prompt.read();
            if(holderPin==null || holderPin.length!=6)throw new Failure("HOLDER_PIN_REJECTED");
            for(byte digit:holderPin)if(digit<'0'||digit>'9')throw new Failure("HOLDER_PIN_REJECTED");
        }
        try(CardClient client=readers.open(job.reader())){
            ProgressSink liveProgress=p->report(client,progress,p);
            if(client.select().getSW()!=0x9000)throw new Failure("WRONG_APPLET");
            status=ok(client.send(0x10,new byte[0]));if(status.length!=4)throw new Failure("WRONG_APPLET");
            if(status[0]!=0){label=new String(ok(client.send(0x11,new byte[0])),StandardCharsets.US_ASCII);key=Base64.getEncoder().encodeToString(client.cardPublicKey().getEncoded());}
            if(!job.operation().equals("INSPECT") && !job.operation().equals("ISSUE")){
                if(!Objects.equals(label,job.cardLabel()) || job.expectedFingerprint()==null || !job.expectedFingerprint().equals(fingerprint(client.cardPublicKey())))throw new Failure("CARD_MISMATCH");
            }
            switch(job.operation()){
                case "INSPECT" -> {}
                case "ISSUE" -> {
                    if(status[0]!=0)throw new Failure("CARD_ALREADY_ISSUED");
                    byte[] init=new byte[24],pin=CardClient.defaultPin();byte[] id=job.cardLabel().getBytes(StandardCharsets.US_ASCII);
                    if(id.length!=18)throw new Failure("CARD_MISMATCH");System.arraycopy(id,0,init,0,18);System.arraycopy(pin,0,init,18,6);
                    try{ok(client.admin(1,init,issuer));}finally{Arrays.fill(init,(byte)0);Arrays.fill(pin,(byte)0);}
                    label=new String(ok(client.send(0x11,new byte[0])),StandardCharsets.US_ASCII);
                    if(!label.equals(job.cardLabel()))throw new Failure("CARD_MISMATCH");
                    PublicKey publicKey=client.cardPublicKey();key=Base64.getEncoder().encodeToString(publicKey.getEncoded());
                    receipt(job,label,fingerprint(publicKey),key);
                    liveProgress.report(new Progress(job.nonce(),"INITIALIZED",label,key));
                    write(client,job,liveProgress,false);ok(client.admin(2,new byte[0],issuer));
                    status=ok(client.send(0x10,new byte[0]));
                    if(!HexFormat.of().formatHex(status).equals("02010300"))throw new Failure("PARTIAL_ISSUANCE");
                }
                case "RECONCILE_ISSUANCE" -> {if(status[0]!=2 || status[1]!=1 || status[3]!=0)throw new Failure("PARTIAL_ISSUANCE");}
                case "LOCK_CHIP" -> {ok(client.admin(3,new byte[0],issuer));status=ok(client.send(0x10,new byte[0]));}
                case "UNLOCK_CHIP" -> {ok(client.admin(4,new byte[0],issuer));status=ok(client.send(0x10,new byte[0]));}
                case "SYNC_PROFILE" -> {
                    if(status[0]!=2 || status[1]!=0)throw new Failure("FIRST_PIN_CHANGE_REQUIRED");
                    try{if(client.send(0x20,holderPin).getSW()!=0x9000)throw new Failure("HOLDER_PIN_REJECTED");}
                    finally{Arrays.fill(holderPin,(byte)0);}
                    try{write(client,job,liveProgress,true);}finally{client.send(0x23,new byte[0]);}
                    status=ok(client.send(0x10,new byte[0]));
                }
                default -> throw new Failure("AGENT_FAILURE");
            }
            return new Result(job.nonce(),true,null,label,key,HexFormat.of().formatHex(status),job.profileVersion());
        }
        }finally{if(holderPin!=null)Arrays.fill(holderPin,(byte)0);exclusive.unlock();}
    }
    private void write(CardClient client,Claim job,ProgressSink progress,boolean update)throws Exception{
        byte[] profile=Base64.getDecoder().decode(job.profileTlvBase64()),original=Base64.getDecoder().decode(job.photoBase64());
        try{
            if(profile.length==0 || profile.length>768 || original.length>8*1024*1024)throw new Failure("AGENT_FAILURE");
            var image=ImageIO.read(new ByteArrayInputStream(original));if(image==null || (long)image.getWidth()*image.getHeight()>16_000_000)throw new Failure("AGENT_FAILURE");
            byte[] photo=PhotoTool.compress(image);
            try{client.writeBlob(false,update,profile,issuer);progress.report(new Progress(job.nonce(),"PROFILE_WRITTEN",job.cardLabel(),null));client.writeBlob(true,update,photo,issuer);progress.report(new Progress(job.nonce(),"PHOTO_WRITTEN",job.cardLabel(),null));}
            finally{Arrays.fill(photo,(byte)0);image.flush();}
        }finally{Arrays.fill(profile,(byte)0);Arrays.fill(original,(byte)0);}
    }
}

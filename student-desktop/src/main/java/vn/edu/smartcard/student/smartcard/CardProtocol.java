package vn.edu.smartcard.student.smartcard;
import vn.edu.smartcard.host.CardClient;
import vn.edu.smartcard.student.auth.Pin6;
import vn.edu.smartcard.student.model.*;
import javax.smartcardio.ResponseAPDU;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Student-only operations. No issuer key, administrative instruction or new binary encoding. */
public final class CardProtocol implements AutoCloseable {
    public record Status(int lifecycle,boolean mustChangePin,int tries,boolean authenticated){}
    public record Identity(String cardId,String fingerprint,Status status){}
    public record Personal(CardProfile profile,byte[] photo,int photoVersion){public void clear(){Arrays.fill(photo,(byte)0);}@Override public String toString(){return "Personal[redacted]";}}
    private final CardClient client;private final Thread owner=Thread.currentThread();private Identity identity;
    public CardProtocol(CardClient client){this.client=client;}
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("Card connection requires its owning worker thread");}
    public Identity connect()throws Exception{
        owner();if(client.select().getSW()!=0x9000)throw new StudentFailure("WRONG_APPLET");Status status=status();
        if(status.lifecycle()==0||status.lifecycle()==1)throw new StudentFailure("CARD_UNISSUED");
        String id=new String(ok(client.send(0x11,new byte[0])),StandardCharsets.US_ASCII);if(!id.matches("SC-[0-9]{8}-[0-9]{6}"))throw new StudentFailure("CARD_MISMATCH");
        identity=new Identity(id,HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(client.cardPublicKey().getEncoded())),status);return identity;
    }
    public Status status()throws Exception{owner();byte[] data=ok(client.send(0x10,new byte[0]));if(data.length!=4||(data[0]&255)>3||(data[2]&255)>3)throw new StudentFailure("WRONG_APPLET");return new Status(data[0]&255,data[1]==1,data[2]&255,data[3]==1);}
    public boolean verify(byte[] pin)throws Exception{owner();Pin6.validate(pin);byte[] data=ok(client.send(0x20,pin));if(data.length!=1)throw new StudentFailure("APDU_DENIED");return data[0]==1;}
    public void change(byte[] pin)throws Exception{owner();Pin6.validate(pin);ok(client.send(0x21,pin));}
    public byte[] login(byte[] challenge)throws Exception{owner();if(challenge.length!=32)throw new StudentFailure("APDU_DENIED");return ok(client.send(0x51,challenge));}
    public byte[] transaction(byte[] context)throws Exception{owner();if(context.length!=65)throw new StudentFailure("APDU_DENIED");return ok(client.send(0x52,context));}
    public Personal personal()throws Exception{
        owner();byte[] metadata=ok(client.send(0x44,new byte[0]));if(metadata.length!=8)throw new StudentFailure("INVALID_PROFILE");int photoSize=u16(metadata,0),chunk=u16(metadata,2),version=u16(metadata,4),profileSize=u16(metadata,6);
        if(chunk!=192||photoSize<1||photoSize>4096||profileSize<1||profileSize>768)throw new StudentFailure("INVALID_PROFILE");byte[] profile=null,photo=null;
        try{profile=read(false,profileSize);photo=read(true,photoSize);CardProfile decoded=ProfileTlv.decode(profile);Personal personal=new Personal(decoded,photo,version);photo=null;return personal;}finally{Pin6.wipe(profile,photo);}
    }
    private byte[] read(boolean photo,int length)throws Exception{
        // CardClient's single APDU implementation is reused; this transport validates SW and chunk sizes.
        byte[] bytes=client.readBlob(photo,length);if(bytes.length!=length){Arrays.fill(bytes,(byte)0);throw new StudentFailure("INVALID_PROFILE");}return bytes;
    }
    public void logout()throws Exception{owner();ok(client.send(0x23,new byte[0]));}
    private static int u16(byte[] b,int offset){return ((b[offset]&255)<<8)|(b[offset+1]&255);}
    public static byte[] ok(ResponseAPDU response){int sw=response.getSW();if(sw==0x9000)return response.getData();if((sw&0xFFF0)==0x63C0)throw new StudentFailure("PIN_INCORRECT",sw&15);if(sw==0x6983)throw new StudentFailure("PIN_BLOCKED",0);if(sw==0x6985)throw new StudentFailure("CARD_LOCKED");if(sw==0x6A80)throw new StudentFailure("APDU_DENIED");throw new StudentFailure("APDU_DENIED");}
    @Override public void close()throws Exception{owner();try{client.send(0x23,new byte[0]);}finally{client.close();identity=null;}}
}

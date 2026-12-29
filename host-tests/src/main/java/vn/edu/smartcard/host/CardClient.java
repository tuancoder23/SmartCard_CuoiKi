package vn.edu.smartcard.host;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.Arrays;
import javax.smartcardio.*;

/** Same APDU client for simulator and PC/SC. Never logs PINs or command data. */
public final class CardClient implements AutoCloseable {
    public static final byte[] AID = {(byte)0xF0,0x45,0x51,0x55,0x49,0x50,1,1};
    public interface Transport { byte[] exchange(byte[] command) throws Exception; }
    private final Transport transport;
    private final AutoCloseable close;
    public CardClient(Transport transport) { this(transport, () -> {}); }
    private CardClient(Transport transport, AutoCloseable close) { this.transport=transport; this.close=close; }
    public static CardClient pcsc(int terminalIndex) throws Exception {
        java.util.List<CardTerminal> terminals=TerminalFactory.getDefault().terminals().list();
        if(terminalIndex<0 || terminalIndex>=terminals.size())throw new IllegalArgumentException("No selected reader");
        return pcsc(terminals.get(terminalIndex));
    }
    public static CardClient pcsc(String terminalName) throws Exception {
        for(CardTerminal terminal:TerminalFactory.getDefault().terminals().list())if(terminal.getName().equals(terminalName))return pcsc(terminal);
        throw new IllegalArgumentException("No selected reader");
    }
    private static CardClient pcsc(CardTerminal terminal) throws Exception {
        Card card=terminal.connect("*");
        try {card.beginExclusive();} catch(CardException error) {card.disconnect(false);throw error;}
        return new CardClient(cmd -> card.getBasicChannel().transmit(new CommandAPDU(cmd)).getBytes(), () -> {
            try {card.endExclusive();} finally {card.disconnect(false);}
        });
    }
    public ResponseAPDU select() throws Exception { return new ResponseAPDU(transport.exchange(new CommandAPDU(0,0xA4,4,0,AID,256).getBytes())); }
    public ResponseAPDU send(int ins,int p1,int p2,byte[] data) throws Exception {
        CommandAPDU apdu=data.length==0 ? new CommandAPDU(0x80,ins,p1,p2,256) : new CommandAPDU(0x80,ins,p1,p2,data,256);
        return new ResponseAPDU(transport.exchange(apdu.getBytes()));
    }
    public ResponseAPDU send(int ins,byte[] data) throws Exception { return send(ins,0,0,data); }
    public ResponseAPDU admin(int ins,int p1,int p2,byte[] data,PrivateKey key) throws Exception {
        byte[] request=new byte[35]; request[0]=(byte)ins;request[1]=(byte)p1;request[2]=(byte)p2;
        System.arraycopy(MessageDigest.getInstance("SHA-256").digest(data),0,request,3,32);
        ResponseAPDU challenge=send(0x70,request); requireSuccess(challenge);
        Signature s=Signature.getInstance("SHA256withECDSA"); s.initSign(key);
        s.update(new byte[]{0x45,0x51,0x41,0x44,0x4D,0x49,0x4E,1}); s.update(challenge.getData());s.update(request);
        requireSuccess(send(0x71,s.sign())); return send(ins,p1,p2,data);
    }
    public ResponseAPDU admin(int ins,byte[] data,PrivateKey key) throws Exception {return admin(ins,0,0,data,key);}
    public void writeBlob(boolean photo,boolean update,byte[] data,PrivateKey key) throws Exception {
        requireSuccess(admin(photo?0x40:(update?0x34:0x30),new byte[]{(byte)(data.length>>>8),(byte)data.length},key));
        for(int off=0;off<data.length;off+=192)requireSuccess(admin(photo?0x41:0x31,off>>>8,off&255,Arrays.copyOfRange(data,off,Math.min(off+192,data.length)),key));
        requireSuccess(admin(photo?0x42:0x32,new byte[0],key));
    }
    public byte[] readBlob(boolean photo,int length) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        for(int off=0;off<length;off+=192) { ResponseAPDU r=send(photo?0x43:0x33,off>>>8,off&255,new byte[0]);requireSuccess(r);out.write(r.getData()); }
        return out.toByteArray();
    }
    public PublicKey cardPublicKey() throws Exception {
        ResponseAPDU e=send(0x50,0,0,new byte[0]), n=send(0x50,1,0,new byte[0]); requireSuccess(e);requireSuccess(n);
        return KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(new BigInteger(1,n.getData()),new BigInteger(1,e.getData())));
    }
    public static KeyPair issuerKey() throws Exception { KeyPairGenerator g=KeyPairGenerator.getInstance("EC");g.initialize(new ECGenParameterSpec("secp256r1"));return g.generateKeyPair(); }
    public static byte[] installation(PublicKey publicKey) {
        ECPublicKey key=(ECPublicKey)publicKey;
        byte[] params=new byte[3+AID.length+65]; params[0]=(byte)AID.length;System.arraycopy(AID,0,params,1,AID.length);
        params[1+AID.length]=0;params[2+AID.length]=65;params[3+AID.length]=4;
        unsigned32(key.getW().getAffineX(),params,4+AID.length);unsigned32(key.getW().getAffineY(),params,36+AID.length);return params;
    }
    private static void unsigned32(BigInteger v,byte[] out,int off) {byte[] b=v.toByteArray();int n=Math.min(32,b.length);System.arraycopy(b,b.length-n,out,off+32-n,n);}
    public static byte[] profile(String fullName) throws Exception {
        String[] values={"SV000001",fullName,"2004-02-29","1","CNTT01","Công nghệ thông tin","sv@example.edu.vn","0901234567"};
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        for(int i=0;i<values.length;i++) { byte[] b=values[i].getBytes(StandardCharsets.UTF_8);out.write(i+1);out.write(b.length>>>8);out.write(b.length);out.write(b); }
        return out.toByteArray();
    }
    /** Fresh array: callers may wipe it after issuance. Never use for a changed PIN. */
    public static byte[] defaultPin() { return new byte[]{'1','2','3','4','5','6'}; }
    /** Random PIN helper retained for legacy host tests, never initial issuance. */
    public static byte[] temporaryPin() { SecureRandom r=new SecureRandom();byte[] b=new byte[6];for(int i=0;i<6;i++)b[i]=(byte)('0'+r.nextInt(10));return b; }
    public static void requireSuccess(ResponseAPDU r) { if(r.getSW()!=0x9000)throw new IllegalStateException(String.format("APDU failed: %04X",r.getSW())); }
    @Override public void close() throws Exception { close.close(); }
}

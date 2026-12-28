package vn.edu.smartcard.host;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.Arrays;

/** Manual provisioning smoke test for a disposable, unissued card; never prints PINs. */
public final class CardTool {
    public static void main(String[] args) throws Exception {
        if(args.length!=3 && args.length!=5)throw new IllegalArgumentException("Usage: point keystore.p12 alias | smoke keystore.p12 alias readerIndex cardId (personalizes an UNISSUED test card)");
        if(!args[0].equals("point") && !args[0].equals("smoke"))throw new IllegalArgumentException("Unknown operation");
        if(System.console()==null)throw new IllegalStateException("Run from an interactive terminal; password is never passed on the command line");
        char[] password=System.console().readPassword("Keystore password: ");
        try {
            KeyStore store=KeyStore.getInstance("PKCS12");
            try(InputStream in=Files.newInputStream(Paths.get(args[1]))) {store.load(in,password);}
            if(args[0].equals("point")) {
                byte[] params=CardClient.installation(store.getCertificate(args[2]).getPublicKey());
                for(int i=params.length-65;i<params.length;i++)System.out.printf("%02X",params[i]&255);System.out.println();
            } else {
                if(args.length!=5)throw new IllegalArgumentException("smoke requires reader index and CardID");
                PrivateKey key=(PrivateKey)store.getKey(args[2],password);
                try(CardClient client=CardClient.pcsc(Integer.parseInt(args[3]))) {smoke(client,key,args[4]);}
                System.out.println("PASS: issuance, first PIN change, encrypted profile/photo round trip and challenge signature");
            }
        } finally {Arrays.fill(password,'\0');}
    }
    public static void smoke(CardClient client,PrivateKey issuer,String cardId) throws Exception {
        CardClient.requireSuccess(client.select());
        javax.smartcardio.ResponseAPDU status=client.send(0x10,new byte[0]);CardClient.requireSuccess(status);
        if(status.getData()[0]!=0)throw new IllegalStateException("Only a disposable UNISSUED card is accepted; no reset or overwrite is performed");
        byte[] temporary=CardClient.temporaryPin(),pin=CardClient.temporaryPin();
        while(Arrays.equals(temporary,pin))pin=CardClient.temporaryPin();
        try {
            byte[] id=cardId.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            if(id.length!=18)throw new IllegalArgumentException("CardID must be 18 ASCII bytes");
            byte[] init=new byte[24];System.arraycopy(id,0,init,0,18);System.arraycopy(temporary,0,init,18,6);
            try {CardClient.requireSuccess(client.admin(1,init,issuer));} finally {Arrays.fill(init,(byte)0);}
            byte[] profile=CardClient.profile("Sinh viên kiểm thử");
            byte[] photo=PhotoTool.compress(new java.awt.image.BufferedImage(64,64,java.awt.image.BufferedImage.TYPE_INT_RGB));
            client.writeBlob(false,false,profile,issuer);client.writeBlob(true,false,photo,issuer);CardClient.requireSuccess(client.admin(2,new byte[0],issuer));
            CardClient.requireSuccess(client.send(0x20,temporary));CardClient.requireSuccess(client.send(0x21,pin));CardClient.requireSuccess(client.send(0x20,pin));
            if(!Arrays.equals(profile,client.readBlob(false,profile.length)) || !Arrays.equals(photo,client.readBlob(true,photo.length)))throw new IllegalStateException("Round-trip mismatch");
            byte[] challenge=new byte[32];new SecureRandom().nextBytes(challenge);
            javax.smartcardio.ResponseAPDU signed=client.send(0x51,challenge);CardClient.requireSuccess(signed);
            Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(client.cardPublicKey());verifier.update(new byte[]{0x45,0x51,1,1});verifier.update(id);verifier.update(challenge);
            if(!verifier.verify(signed.getData()))throw new IllegalStateException("Card identity signature failed");
            CardClient.requireSuccess(client.send(0x23,new byte[0]));
        } finally {Arrays.fill(temporary,(byte)0);Arrays.fill(pin,(byte)0);}
    }
}

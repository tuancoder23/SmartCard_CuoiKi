package vn.edu.smartcard.backend.card;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import vn.edu.smartcard.backend.common.DomainError;
public final class CardSignatures {
    private CardSignatures(){}
    public static byte[] decode(String base64){try{return Base64.getDecoder().decode(base64);}catch(RuntimeException e){throw new DomainError("INVALID_ENCODING",400);}}
    public static RSAPublicKey publicKey(byte[] der){
        try {var key=(RSAPublicKey)KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));DomainError.require(key.getModulus().bitLength()==2048 && key.getPublicExponent().intValueExact()==65537,"INVALID_CARD_PUBLIC_KEY");return key;}
        catch(GeneralSecurityException|ClassCastException|ArithmeticException e){throw new DomainError("INVALID_CARD_PUBLIC_KEY",400);}
    }
    public static byte[] login(String cardId,byte[] nonce){return ByteBuffer.allocate(54).put(new byte[]{0x45,0x51,1,1}).put(cardId.getBytes(StandardCharsets.US_ASCII)).put(nonce).array();}
    public static byte[] transactionData(String transactionId,byte action,String equipmentId,byte[] nonce){return ByteBuffer.allocate(65).put(uuid(transactionId)).put(action).put(uuid(equipmentId)).put(nonce).array();}
    public static byte[] transaction(String cardId,byte[] data){return ByteBuffer.allocate(22+data.length).put(new byte[]{0x45,0x51,1,2}).put(cardId.getBytes(StandardCharsets.US_ASCII)).put(data).array();}
    private static byte[] uuid(String value){UUID id=UUID.fromString(value);return ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();}
    public static void verify(byte[] key,byte[] bytes,byte[] signature){
        if(signature.length!=256)throw new DomainError("INVALID_CARD_SIGNATURE",401);
        try {Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(publicKey(key));verifier.update(bytes);if(!verifier.verify(signature))throw new DomainError("INVALID_CARD_SIGNATURE",401);}
        catch(GeneralSecurityException e){throw new DomainError("INVALID_CARD_SIGNATURE",401);}
    }
}

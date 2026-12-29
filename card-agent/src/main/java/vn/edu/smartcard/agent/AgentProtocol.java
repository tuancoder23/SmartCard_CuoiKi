package vn.edu.smartcard.agent;
import java.util.List;
public final class AgentProtocol {
    private AgentProtocol(){}
    public record Reader(String name,boolean present){}
    public record Heartbeat(List<Reader> readers){}
    public record Paired(String id,String token,String expiresAt){}
    public record Claim(String id,String operation,String reader,String nonce,String cardLabel,String expectedFingerprint,String profileTlvBase64,String photoBase64,long profileVersion){}
    public record Progress(String nonce,String stage,String cardLabel,String publicKey){}
    public record Result(String nonce,boolean success,String errorCode,String cardLabel,String publicKey,String chipStatus,long profileVersion){}
}

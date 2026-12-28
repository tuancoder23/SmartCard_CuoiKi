package vn.edu.smartcard.backend.auth;
public record Actor(String sessionId,String principalType,String principalId,String cardId,String studentId) {
    public boolean admin(){return "ADMIN".equals(principalType);}
}

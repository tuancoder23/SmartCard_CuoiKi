package vn.edu.smartcard.backend.common;
public class DomainError extends RuntimeException {
    public final String code;public final int status;
    public DomainError(String code,int status){super(code);this.code=code;this.status=status;}
    public static void require(boolean condition,String code){if(!condition)throw new DomainError(code,409);}
    public static DomainError missing(){return new DomainError("NOT_FOUND",404);}
}

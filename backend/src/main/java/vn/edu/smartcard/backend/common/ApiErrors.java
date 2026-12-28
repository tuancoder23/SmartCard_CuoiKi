package vn.edu.smartcard.backend.common;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.dao.*;
import java.time.Instant;
import java.util.UUID;
@RestControllerAdvice
public class ApiErrors {
    private final vn.edu.smartcard.backend.audit.AuditService audit;
    public ApiErrors(vn.edu.smartcard.backend.audit.AuditService audit){this.audit=audit;}
    public record ErrorBody(String code,String requestId,Instant timestamp){}
    @ExceptionHandler(DomainError.class) ResponseEntity<ErrorBody> domain(DomainError e){
        if(java.util.Set.of("INVALID_CARD_SIGNATURE","CHALLENGE_ALREADY_USED","CHALLENGE_EXPIRED","CHALLENGE_OWNER_MISMATCH","CHALLENGE_SESSION_MISMATCH","ISSUANCE_OPERATOR_MISMATCH").contains(e.code)){
            var authentication=org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            var actor=authentication!=null && authentication.getPrincipal() instanceof vn.edu.smartcard.backend.auth.Actor a?a:null;audit.securityFailure(actor,e.code);
        }
        return body(e.status,e.code);
    }
    @ExceptionHandler({MethodArgumentNotValidException.class,IllegalArgumentException.class,org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.multipart.MaxUploadSizeExceededException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,org.springframework.web.bind.ServletRequestBindingException.class,org.springframework.web.multipart.support.MissingServletRequestPartException.class}) ResponseEntity<ErrorBody> invalid(Exception e){return body(400,"INVALID_REQUEST");}
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class) ResponseEntity<ErrorBody> notFound(Exception e){return body(404,"NOT_FOUND");}
    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class) ResponseEntity<ErrorBody> media(Exception e){return body(415,"UNSUPPORTED_MEDIA_TYPE");}
    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class) ResponseEntity<ErrorBody> method(Exception e){return body(405,"METHOD_NOT_ALLOWED");}
    @ExceptionHandler({DataIntegrityViolationException.class,ConcurrencyFailureException.class}) ResponseEntity<ErrorBody> conflict(Exception e){return body(409,"CONCURRENT_OR_DUPLICATE_OPERATION");}
    @ExceptionHandler(Exception.class) ResponseEntity<ErrorBody> unexpected(Exception e){return body(500,"INTERNAL_ERROR");}
    private ResponseEntity<ErrorBody> body(int status,String code){return ResponseEntity.status(status).body(new ErrorBody(code,UUID.randomUUID().toString(),Instant.now()));}
}

package vn.edu.smartcard.backend.auth;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
@RestController @RequestMapping("/api/v1")
public class AuthController {
    private final AuthService auth;public AuthController(AuthService auth){this.auth=auth;}
    public record Login(@NotBlank @Size(max=80) String username,@NotBlank @Size(max=128) String password){}
    @PostMapping("/admin/auth/login") public AuthService.SessionView login(@Valid @RequestBody Login input){return auth.login(input.username(),input.password());}
    @PostMapping("/auth/logout") public void logout(@AuthenticationPrincipal Actor actor){auth.logout(actor);}
    @GetMapping("/auth/me") public Actor me(@AuthenticationPrincipal Actor actor){return actor;}
}

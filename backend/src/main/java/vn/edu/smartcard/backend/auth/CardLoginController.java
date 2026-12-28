package vn.edu.smartcard.backend.auth;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
@RestController @RequestMapping("/api/v1/card/auth")
public class CardLoginController {
    private final CardLoginService service;public CardLoginController(CardLoginService service){this.service=service;}
    public record Card(@NotBlank @Pattern(regexp="SC-[0-9]{8}-[0-9]{6}") String cardId){}
    public record Proof(@NotBlank @Size(max=36) String challengeId,@NotBlank @Size(max=1024) String signature){}
    @PostMapping("/challenge") public CardLoginService.ChallengeView challenge(@Valid @RequestBody Card input){return service.challenge(input.cardId());}
    @PostMapping("/verify") public AuthService.SessionView verify(@Valid @RequestBody Proof input){return service.verify(input.challengeId(),input.signature());}
}

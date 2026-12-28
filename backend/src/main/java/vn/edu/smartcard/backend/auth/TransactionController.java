package vn.edu.smartcard.backend.auth;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
@RestController @RequestMapping("/api/v1/user/transactions")
public class TransactionController {
    private final TransactionAuthorizer service;public TransactionController(TransactionAuthorizer service){this.service=service;}
    @PostMapping("/challenge") public CardLoginService.ChallengeView create(@AuthenticationPrincipal Actor a,@RequestBody TransactionAuthorizer.Input i){return service.create(a,i);}
    @PostMapping("/{id}/authorize") public void authorize(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody CardLoginController.Proof i){if(!id.equals(i.challengeId()))throw new vn.edu.smartcard.backend.common.DomainError("CHALLENGE_ID_MISMATCH",400);service.authorize(a,id,i.signature());}
}

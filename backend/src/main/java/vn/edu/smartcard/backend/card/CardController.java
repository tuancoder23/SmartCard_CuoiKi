package vn.edu.smartcard.backend.card;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import vn.edu.smartcard.backend.auth.Actor;
import vn.edu.smartcard.backend.common.PageView;
@RestController @RequestMapping("/api/v1/admin/cards")
public class CardController {
    private final CardService service;public CardController(CardService service){this.service=service;}
    public record Start(@NotBlank String studentId){}public record Complete(@NotBlank @Size(max=1500) String publicKey){}public record Reason(@NotBlank @Size(max=500) String reason){}public record Sync(@Min(1) long version){}
    @GetMapping public PageView<CardService.CardView> list(@AuthenticationPrincipal Actor a,@RequestParam(required=false) String studentId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(a,studentId,page,size);}
    @PostMapping("/issuances") public CardService.IssuanceView start(@AuthenticationPrincipal Actor a,@Valid @RequestBody Start i){return service.start(a,i.studentId());}
    @GetMapping("/issuances/{id}") public CardService.IssuanceView get(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.get(a,id);}
    @GetMapping("/issuances/{id}/photo") public org.springframework.http.ResponseEntity<byte[]> photo(@AuthenticationPrincipal Actor a,@PathVariable String id){var r=service.photo(a,id);return org.springframework.http.ResponseEntity.ok().contentType(org.springframework.http.MediaType.parseMediaType(r.photoContentType)).body(r.photo);}
    @PostMapping("/issuances/{id}/complete") public CardService.CardView complete(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody Complete i){return service.complete(a,id,i.publicKey());}
    @PostMapping("/issuances/{id}/fail") public CardService.CardView fail(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody Reason i){return service.fail(a,id,i.reason());}
    @PostMapping("/{id}/lock") public CardService.CardView lock(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody Reason i){return service.lifecycle(a,id,"LOCKED",i.reason());}
    @PostMapping("/{id}/unlock") public CardService.CardView unlock(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.lifecycle(a,id,"ACTIVE","");}
    @PostMapping("/{id}/revoke") public CardService.CardView revoke(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody Reason i){return service.lifecycle(a,id,"REVOKED",i.reason());}
    @PostMapping("/{id}/profile-sync") public CardService.CardView synced(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody Sync i){return service.synced(a,id,i.version());}
}

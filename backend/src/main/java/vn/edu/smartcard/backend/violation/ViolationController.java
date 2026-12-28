package vn.edu.smartcard.backend.violation;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import vn.edu.smartcard.backend.auth.Actor;
import vn.edu.smartcard.backend.common.PageView;
@RestController @RequestMapping("/api/v1")
public class ViolationController {
    private final ViolationService service;public ViolationController(ViolationService service){this.service=service;}
    @GetMapping({"/admin/violations","/user/violations"}) public PageView<ViolationService.View> list(@AuthenticationPrincipal Actor a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(a,page,size);}
    @PostMapping("/admin/violations/{id}/settle") public ViolationService.View settle(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.settle(a,id);}
}

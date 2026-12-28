package vn.edu.smartcard.backend.returning;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.borrowing.WorkflowViews;
import vn.edu.smartcard.backend.common.PageView;
@RestController @RequestMapping("/api/v1")
public class ReturnController {
    private final ReturnService service;public ReturnController(ReturnService service){this.service=service;}
    @PostMapping("/user/return-requests") public WorkflowViews.ReturnView request(@AuthenticationPrincipal Actor a,@Valid @RequestBody CardLoginController.Proof i){return service.request(a,i);}
    @GetMapping({"/admin/return-requests","/user/return-requests"}) public PageView<WorkflowViews.ReturnView> list(@AuthenticationPrincipal Actor a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(a,page,size);}
    @PostMapping("/admin/return-requests/{id}/confirm") public WorkflowViews.ReturnView confirm(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody ReturnService.Confirmation i){return service.confirm(a,id,i);}
    @PostMapping("/admin/borrow-records/{id}/exceptional-return") public WorkflowViews.ReturnView exceptional(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody ReturnService.Confirmation i){return service.exceptional(a,id,i);}
}

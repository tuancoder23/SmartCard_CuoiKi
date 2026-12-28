package vn.edu.smartcard.backend.borrowing;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.common.PageView;
@RestController @RequestMapping("/api/v1")
public class BorrowController {
    public record Reason(@NotBlank @Size(max=500) String reason){}public record Confirmation(@NotBlank String challengeId){}
    private final BorrowService service;public BorrowController(BorrowService service){this.service=service;}
    @PostMapping("/user/borrow-requests") public WorkflowViews.RequestView request(@AuthenticationPrincipal Actor a,@Valid @RequestBody CardLoginController.Proof i){return service.request(a,i);}
    @GetMapping({"/admin/borrow-requests","/user/borrow-requests"}) public PageView<WorkflowViews.RequestView> list(@AuthenticationPrincipal Actor a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.requests(a,page,size);}
    @GetMapping({"/admin/borrow-requests/{id}","/user/borrow-requests/{id}"}) public WorkflowViews.RequestView get(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.get(a,id);}
    @PostMapping("/admin/borrow-requests/{id}/approve") public WorkflowViews.RequestView approve(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.approve(a,id);}
    @PostMapping("/admin/borrow-requests/{id}/reject") public WorkflowViews.RequestView reject(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody Reason i){return service.reject(a,id,i.reason());}
    @PostMapping("/user/borrow-requests/{id}/cancel") public WorkflowViews.RequestView cancel(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.cancel(a,id);}
    @PostMapping("/admin/borrow-requests/{id}/handover") public WorkflowViews.RecordView handover(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody Confirmation i){return service.handover(a,id,i.challengeId());}
    @GetMapping({"/admin/borrow-records","/user/borrow-records","/user/history"}) public PageView<WorkflowViews.RecordView> records(@AuthenticationPrincipal Actor a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.records(a,page,size);}
    @GetMapping("/user/borrow-eligibility") public EligibilityService.Eligibility eligible(@AuthenticationPrincipal Actor a,@RequestParam(required=false) String equipmentId){return service.eligibility(a,equipmentId);}
}

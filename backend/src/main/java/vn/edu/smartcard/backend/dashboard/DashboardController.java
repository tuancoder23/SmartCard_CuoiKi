package vn.edu.smartcard.backend.dashboard;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import vn.edu.smartcard.backend.auth.Actor;
import vn.edu.smartcard.backend.common.PageView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
@RestController @RequestMapping("/api/v1/admin")
public class DashboardController {
    public record Value(@NotBlank @Size(max=1000) String value){}
    private final DashboardService service;public DashboardController(DashboardService service){this.service=service;}
    @GetMapping("/dashboard") public DashboardService.Dashboard dashboard(@AuthenticationPrincipal Actor a){return service.dashboard(a);}
    @GetMapping("/audit-logs") public PageView<DashboardService.AuditView> logs(@AuthenticationPrincipal Actor a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.logs(a,page,size);}
    @GetMapping("/settings") public List<DashboardService.Setting> settings(@AuthenticationPrincipal Actor a){return service.settings(a);}
    @PutMapping("/settings/{key}") public void update(@AuthenticationPrincipal Actor a,@PathVariable String key,@Valid @RequestBody Value i){service.setting(a,key,i.value());}
}

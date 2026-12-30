package vn.edu.smartcard.backend.agent;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import vn.edu.smartcard.backend.auth.Actor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
@RestController @RequestMapping("/api/v1")
public class AgentController {
    private final AgentService service;private final TrustedAgentService trusted;
    public AgentController(AgentService service,TrustedAgentService trusted){this.service=service;this.trusted=trusted;}
    @PostMapping("/agent/register") public TrustedAgentService.Registered register(@Valid @RequestBody TrustedAgentService.Registration input){return trusted.register(input);}
    @PostMapping("/agent/auth/challenge") public TrustedAgentService.Challenge challenge(@Valid @RequestBody TrustedAgentService.Device input){return trusted.challenge(input);}
    @PostMapping("/agent/auth/verify") public AgentService.Paired verify(@Valid @RequestBody TrustedAgentService.Proof input){return trusted.authenticate(input);}
    @PostMapping("/admin/card-agents/{id}/revoke") public void revoke(@AuthenticationPrincipal Actor a,@PathVariable String id){trusted.revoke(a,id);}
    public record Pair(@NotBlank @Size(max=80) String code){}
    @PostMapping("/admin/card-agents/pairings") public AgentService.Pairing pairing(@AuthenticationPrincipal Actor a){return service.pairing(a);}
    @GetMapping("/admin/card-agents") public List<AgentService.AgentView> agents(@AuthenticationPrincipal Actor a){return service.agents(a);}
    @PostMapping("/admin/card-agents/{id}/jobs") public AgentService.JobView create(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody AgentService.Create input){return service.create(a,id,input);}
    @GetMapping("/admin/card-agents/jobs/{id}") public AgentService.JobView job(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.job(a,id);}
    @GetMapping("/admin/card-agents/issuances/{id}/jobs") public List<AgentService.JobView> history(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.history(a,id);}
    @PostMapping("/agent/pair") public AgentService.Paired pair(@Valid @RequestBody Pair input){return service.pair(input.code());}
    @PostMapping("/agent/heartbeat") public void heartbeat(@RequestHeader(value="Authorization",required=false) String h,@Valid @RequestBody AgentService.Heartbeat input){service.heartbeat(h,input);}
    @PostMapping("/agent/claim") public AgentService.Claim claim(@RequestHeader(value="Authorization",required=false) String h){return service.claim(h);}
    @PostMapping("/agent/jobs/{id}/progress") public void progress(@RequestHeader(value="Authorization",required=false) String h,@PathVariable String id,@Valid @RequestBody AgentService.Progress input){service.progress(h,id,input);}
    @PostMapping("/agent/jobs/{id}/complete") public AgentService.JobView complete(@RequestHeader(value="Authorization",required=false) String h,@PathVariable String id,@Valid @RequestBody AgentService.Result input){return service.complete(h,id,input);}
}

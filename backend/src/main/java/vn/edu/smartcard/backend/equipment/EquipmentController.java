package vn.edu.smartcard.backend.equipment;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import vn.edu.smartcard.backend.auth.Actor;
import vn.edu.smartcard.backend.common.PageView;
import java.util.List;
@RestController @RequestMapping("/api/v1")
public class EquipmentController {
    private final EquipmentService service;public EquipmentController(EquipmentService service){this.service=service;}
    public record State(@jakarta.validation.constraints.NotBlank String status){}
    @GetMapping({"/admin/equipment","/user/equipment"}) public PageView<EquipmentService.View> list(@AuthenticationPrincipal Actor a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(a,page,size);}
    @GetMapping({"/admin/equipment/{id}","/user/equipment/{id}"}) public EquipmentService.View get(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.get(a,id);}
    @PostMapping("/admin/equipment") public EquipmentService.View create(@AuthenticationPrincipal Actor a,@Valid @RequestBody EquipmentService.Input i){return service.create(a,i);}
    @PutMapping("/admin/equipment/{id}") public EquipmentService.View update(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody EquipmentService.Input i){return service.update(a,id,i);}
    @PostMapping("/admin/equipment/{id}/status") public EquipmentService.View state(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody State i){return service.state(a,id,i.status());}
    @PostMapping("/admin/equipment-categories") public EquipmentService.CategoryView category(@AuthenticationPrincipal Actor a,@Valid @RequestBody EquipmentService.CategoryInput i){return service.category(a,i);}
    @GetMapping("/admin/equipment-categories/{id}") public EquipmentService.CategoryView category(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.category(a,id);}
    @PutMapping("/admin/equipment-categories/{id}") public EquipmentService.CategoryView updateCategory(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody EquipmentService.CategoryInput i){return service.updateCategory(a,id,i);}
    @GetMapping({"/admin/equipment-categories","/user/equipment-categories"}) public List<EquipmentService.CategoryView> categories(@AuthenticationPrincipal Actor a){return service.categories(a);}
}

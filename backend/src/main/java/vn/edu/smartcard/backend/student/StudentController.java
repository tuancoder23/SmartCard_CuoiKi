package vn.edu.smartcard.backend.student;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;
import vn.edu.smartcard.backend.auth.Actor;
import vn.edu.smartcard.backend.common.PageView;
@RestController @RequestMapping("/api/v1")
public class StudentController {
    private final StudentService service;public StudentController(StudentService service){this.service=service;}
    public record Status(@jakarta.validation.constraints.NotNull String status){}
    @GetMapping("/admin/students") public PageView<StudentService.View> list(@AuthenticationPrincipal Actor a,@RequestParam(defaultValue="") String search,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(a,search,page,size);}
    @PostMapping("/admin/students") @ResponseStatus(HttpStatus.CREATED) public StudentService.View create(@AuthenticationPrincipal Actor a,@Valid @RequestBody StudentService.Input i){return service.create(a,i);}
    @GetMapping("/admin/students/{id}") public StudentService.View get(@AuthenticationPrincipal Actor a,@PathVariable String id){return service.get(a,id);}
    @PutMapping("/admin/students/{id}") public StudentService.View update(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody StudentService.Input i){return service.update(a,id,i);}
    @PostMapping(value="/admin/students/{id}/photo",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) public StudentService.View photo(@AuthenticationPrincipal Actor a,@PathVariable String id,@RequestPart MultipartFile file)throws java.io.IOException{return service.photo(a,id,file.getBytes());}
    @PostMapping("/admin/students/{id}/status") public StudentService.View status(@AuthenticationPrincipal Actor a,@PathVariable String id,@Valid @RequestBody Status i){return service.status(a,id,i.status());}
    @GetMapping("/admin/students/{id}/photo") public ResponseEntity<byte[]> image(@AuthenticationPrincipal Actor a,@PathVariable String id){Student r=service.image(a,id);return ResponseEntity.ok().contentType(MediaType.parseMediaType(r.photoContentType)).header("X-Content-Type-Options","nosniff").body(r.photo);}
    @GetMapping("/user/profile") public StudentService.View own(@AuthenticationPrincipal Actor a){return service.get(a,a.studentId());}
    @GetMapping("/user/profile/photo") public ResponseEntity<byte[]> ownPhoto(@AuthenticationPrincipal Actor a){return image(a,a.studentId());}
}

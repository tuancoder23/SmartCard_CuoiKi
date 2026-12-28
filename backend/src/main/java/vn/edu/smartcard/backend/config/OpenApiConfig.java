package vn.edu.smartcard.backend.config;
import org.springframework.context.annotation.*;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OpenApiCustomizer;
import java.util.List;
@Configuration
public class OpenApiConfig {
    @Bean OpenAPI specification(){return new OpenAPI().info(new Info().title("Smart Card Equipment API").version("v1")).addSecurityItem(new SecurityRequirement().addList("bearerAuth"));}
    @Bean OpenApiCustomizer publicAuthenticationRoutes(){return api->{for(String path:List.of("/api/v1/admin/auth/login","/api/v1/card/auth/challenge","/api/v1/card/auth/verify")){var item=api.getPaths().get(path);if(item!=null)item.readOperations().forEach(o->o.setSecurity(List.of()));}};}
}

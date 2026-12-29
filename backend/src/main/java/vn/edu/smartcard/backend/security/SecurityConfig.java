package vn.edu.smartcard.backend.security;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
@Configuration
public class SecurityConfig {
    @Bean SecurityFilterChain security(HttpSecurity http,TokenFilter filter)throws Exception {
        return http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a->a.requestMatchers("/api/v1/agent/**","/api/v1/admin/auth/login","/api/v1/card/auth/challenge","/api/v1/card/auth/verify","/v3/api-docs/**","/swagger-ui/**","/swagger-ui.html").permitAll()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN").requestMatchers("/api/v1/user/**").hasRole("USER").anyRequest().authenticated())
            .exceptionHandling(e->e.authenticationEntryPoint((q,r,x)->TokenFilter.error(r,401,"AUTHENTICATION_REQUIRED")).accessDeniedHandler((q,r,x)->TokenFilter.error(r,403,"FORBIDDEN")))
            .addFilterBefore(filter,UsernamePasswordAuthenticationFilter.class).build();
    }
}

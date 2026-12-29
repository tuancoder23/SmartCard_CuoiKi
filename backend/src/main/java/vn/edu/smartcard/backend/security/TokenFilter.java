package vn.edu.smartcard.backend.security;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import vn.edu.smartcard.backend.auth.*;
import vn.edu.smartcard.backend.common.DomainError;
import java.util.*;
import org.slf4j.MDC;
@Component
public class TokenFilter extends OncePerRequestFilter {
    @Override protected boolean shouldNotFilter(HttpServletRequest request){return request.getRequestURI().startsWith(request.getContextPath()+"/api/v1/agent/");}
    private final AuthService auth;public TokenFilter(AuthService auth){this.auth=auth;}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException {
        String requestId=UUID.randomUUID().toString();MDC.put("requestId",requestId);response.setHeader("X-Request-ID",requestId);
        try {
            String header=request.getHeader("Authorization");
            if(header!=null){
                if(!header.startsWith("Bearer ")){error(response,401,"SESSION_INVALID");return;}
                try {Actor actor=auth.resolve(header.substring(7));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor,null,List.of(new SimpleGrantedAuthority("ROLE_"+actor.principalType()))));}
                catch(DomainError e){error(response,401,"SESSION_INVALID");return;}
            }
            chain.doFilter(request,response);
        } finally {MDC.remove("requestId");SecurityContextHolder.clearContext();}
    }
    static void error(HttpServletResponse response,int status,String code)throws IOException {response.setStatus(status);response.setContentType("application/json");response.getWriter().write("{\"code\":\""+code+"\"}");}
}

package modutta.shared;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.support.*;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** /v1 아래의 모든 요청에서 신분증을 확인해요. 실습용이라 토큰 표를 설정에 두었어요. */
@Component
public class AuthFilter extends OncePerRequestFilter implements WebMvcConfigurer, HandlerMethodArgumentResolver {
    @ConfigurationProperties("modutta") public record Tokens(Map<String, String> tokens) {}

    private final Map<String, String> tokens;
    AuthFilter(Tokens t) { this.tokens = t.tokens(); }

    // #region check
    @Override protected void doFilterInternal(HttpServletRequest q, HttpServletResponse a, FilterChain next) throws ServletException, IOException {
        String header = q.getHeader("Authorization");
        String known = header != null && header.startsWith("Bearer ") ? tokens.get(header.substring(7)) : null;
        if (known == null) {                                     // 누구인지 모르면 여기서 끝나요
            a.setStatus(401); a.setHeader("WWW-Authenticate", "Bearer"); a.setContentType("application/problem+json;charset=UTF-8");
            a.getWriter().write("{\"title\":\"로그인이 필요해요\",\"status\":401}");
            return;
        }
        String[] p = known.split(":");
        q.setAttribute("caller", new Caller(p[0], p[1], Caller.Role.valueOf(p[2])));
        next.doFilter(q, a);
    }
    // #endregion
    @Override protected boolean shouldNotFilter(HttpServletRequest q) { return !q.getRequestURI().startsWith("/v1/"); }

    // 컨트롤러가 Caller를 매개변수로 받게 해요
    @Override public void addArgumentResolvers(java.util.List<HandlerMethodArgumentResolver> all) { all.add(this); }
    @Override public boolean supportsParameter(MethodParameter p) { return p.getParameterType() == Caller.class; }
    @Override public Object resolveArgument(MethodParameter p, ModelAndViewContainer m, NativeWebRequest r, WebDataBinderFactory f) {
        return r.getAttribute("caller", 0);
    }
}

package bike.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.*;

/** 실습용 토큰을 읽어 누구인지 알아봐요. 진짜 서비스의 토큰 검사가 아니에요. */
class TokenFilter extends OncePerRequestFilter {
    private static final Map<String, String> TENANT_OF = new HashMap<>(Map.of("U1", "A", "U2", "A", "U9", "B"));
    static { for (int i = 1; i <= 100; i++) TENANT_OF.put("L" + i, "A"); }      // 37장의 부하 시험에 쓰는 백 명

    // #region token
    @Override protected void doFilterInternal(HttpServletRequest q, HttpServletResponse a,
                                              FilterChain next) throws ServletException, IOException {
        String header = q.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer test-")) {
            String rider = header.substring("Bearer test-".length());
            String tenant = TENANT_OF.get(rider);
            if (tenant != null) login(rider, tenant);
        }
        next.doFilter(q, a);
    }
    private static void login(String rider, String tenant) {
        var authorities = List.of(new SimpleGrantedAuthority("TENANT_" + tenant));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(rider, null, authorities));
    }
    // #endregion
}

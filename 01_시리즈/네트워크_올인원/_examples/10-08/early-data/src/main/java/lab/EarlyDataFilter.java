package lab;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class EarlyDataFilter extends OncePerRequestFilter {
    private static final Set<String> SAFE = Set.of("GET", "HEAD", "OPTIONS");

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean early = request.getHeader("Early-Data") != null;
        if (early && !SAFE.contains(request.getMethod())) {
            // 425: 핸드셰이크가 끝난 뒤에 다시 보내 주세요
            response.setStatus(HttpStatus.TOO_EARLY.value());
            return;
        }
        chain.doFilter(request, response);
    }
}

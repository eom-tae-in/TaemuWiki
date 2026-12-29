package modutta.shared;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;
import org.slf4j.*;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

/** 요청마다 한 줄. 주소의 실제 값, 토큰, 본문은 적지 않고 경로의 모양과 대여 번호만 적어요. */
@Component @Order(Ordered.HIGHEST_PRECEDENCE)
class AccessLine extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger("access");
    private static final Pattern PARENT = Pattern.compile("00-([0-9a-f]{32})-[0-9a-f]{16}-[0-9a-f]{2}"), RIDE = Pattern.compile("R\\d{1,18}");

    // #region line
    @Override protected void doFilterInternal(HttpServletRequest q, HttpServletResponse a, FilterChain next)
            throws ServletException, IOException {
        var given = PARENT.matcher(Objects.toString(q.getHeader("traceparent"), ""));
        String trace = given.matches() ? given.group(1) : UUID.randomUUID().toString().replace("-", "");
        MDC.put("trace", trace); a.setHeader("X-Trace-Id", trace);       // 문의할 때 부를 번호
        long from = System.nanoTime();
        try { next.doFilter(q, a); }
        finally {
            var who = (Caller) q.getAttribute("caller");
            log.info("trace={} region={} {} {} status={} ms={} ride={}", trace.substring(0, 8),
                who == null ? "-" : who.tenant(), q.getMethod(),
                q.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE),  // /v1/rides/{id}/return
                a.getStatus(), (System.nanoTime() - from) / 1_000_000, ride(q, a));
            MDC.remove("trace");
        }
    }
    // #endregion
    private static String ride(HttpServletRequest q, HttpServletResponse a) {
        for (String place : new String[] {a.getHeader("Location"), q.getRequestURI()})
            if (place != null) { var m = RIDE.matcher(place); if (m.find()) return m.group(); }
        return "-";
    }
    @Override protected boolean shouldNotFilter(HttpServletRequest q) { return q.getRequestURI().startsWith("/actuator"); }
}

package modutta.shared;

import jakarta.servlet.http.*;
import java.util.Map;
import java.util.concurrent.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

/** 컨트롤러에 들어가기 전의 문. 한 지역이 자리를 다 차지하거나 한 사람이 너무 자주 누르는 것을 막아요. 이 서버 안에서만 세요. */
@Component
class Gate implements HandlerInterceptor, WebMvcConfigurer {
    @ConfigurationProperties("modutta.gate") record Limits(int perRegion, int perUserBurst, double perUserPerSecond) {}

    private final Limits max;
    private final Map<String, Semaphore> seats = new ConcurrentHashMap<>();
    private final Map<String, Bucket> users = new ConcurrentHashMap<>();     // 운영에서는 오래 안 쓴 사람을 지워야 해요
    Gate(Limits max) { this.max = max; }

    // #region gate
    @Override public boolean preHandle(HttpServletRequest q, HttpServletResponse a,
                                       Object handler) {
        var who = (Caller) q.getAttribute("caller");
        if (max.perUserBurst() > 0 && !bucketOf(who).take()) {
            a.setHeader("Retry-After", "1");              // 당신이 너무 자주 불렀어요
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "too-many-requests",
                "잠시 뒤에 다시 눌러 주세요", "WAIT_AND_RETRY");
        }
        if (max.perRegion() > 0 && !seatsOf(who).tryAcquire()) {
            a.setHeader("Retry-After", "2");              // 우리가 지금 바빠요
            throw new Problem(HttpStatus.SERVICE_UNAVAILABLE, "region-busy",
                "지금 이용자가 많아요", "CHECK_STATUS_THEN_RETRY");
        }
        return true;
    }
    @Override public void afterCompletion(HttpServletRequest q, HttpServletResponse a,
                                          Object handler, Exception e) {
        if (max.perRegion() > 0) seatsOf((Caller) q.getAttribute("caller")).release();
    }
    // #endregion
    private Semaphore seatsOf(Caller who) { return seats.computeIfAbsent(who.tenant(), t -> new Semaphore(max.perRegion())); }
    private Bucket bucketOf(Caller who) { return users.computeIfAbsent(who.tenant() + "/" + who.user(), u -> new Bucket(max.perUserBurst(), max.perUserPerSecond())); }

    static final class Bucket {
        final double size, rate; double left; long at = System.nanoTime();
        Bucket(double size, double rate) { this.size = size; this.rate = rate; left = size; }
        synchronized boolean take() {
            long now = System.nanoTime(); left = Math.min(size, left + (now - at) / 1e9 * rate); at = now;
            if (left < 1) return false;
            left--; return true;
        }
    }
    @Override public void addInterceptors(InterceptorRegistry all) { all.addInterceptor(this).addPathPatterns("/v1/**"); }
}

package cafe.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** 배포로 나가는 서버의 퇴근길. 문을 연 채 조금 더 일하면서, 단골에게 "다음엔 새로 연결하세요"라고 말해요. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LeavingServer extends OncePerRequestFilter implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(LeavingServer.class);
    private final Duration delay;
    private volatile boolean running;
    private volatile boolean leaving;

    public LeavingServer(@Value("${cafe.shutdown-delay:0s}") Duration delay) {
        this.delay = delay;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (leaving) {
            response.setHeader("Connection", "close");
        }
        chain.doFilter(request, response);
    }

    @Override
    public void start() {
        running = true;
    }

    @Override
    public void stop() {
        leaving = true;
        log.info("{} 동안 손님을 더 받고 문을 닫아요", delay);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE;                 // 가장 먼저 멈춰요. 톰캣은 그다음이라 5초 동안 문이 열려 있어요
    }
}

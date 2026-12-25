package ch47;

import static kit.Kit.*;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.resilience.annotation.Retryable;

/** 스프링 프레임워크 7에 든 다시 하기와 동시 실행 제한이 정말 어떻게 도는지 세어 봐요. */
public class SpringLimits {
    //#region points
    public static class Points {
        final AtomicInteger calls = new AtomicInteger();

        @Retryable(maxRetries = 2, delay = 100, multiplier = 2, jitter = 50)
        public void again() { calls.incrementAndGet(); throw new Down(); }

        @ConcurrencyLimit(5)                                   // 넘치면 줄을 서요
        public void waits() { busy(); }

        @ConcurrencyLimit(value = 5,
                policy = ConcurrencyLimit.ThrottlePolicy.REJECT) // 넘치면 거절
        public void rejects() { busy(); }
        //#endregion
        final AtomicInteger inside = new AtomicInteger(), most = new AtomicInteger();
        void busy() { most.accumulateAndGet(inside.incrementAndGet(), Math::max); nap(300); inside.decrementAndGet(); }
    }
    static class Down extends RuntimeException { Down() { super("보상이 멈춤"); } }
    @Configuration @EnableResilientMethods static class Config { @Bean Points points() { return new Points(); } }

    static void twenty(String name, Points p, AtomicInteger most, Runnable work) {
        most.set(0); var ok = new AtomicInteger(); var no = new AtomicInteger(); var all = new ArrayList<CompletableFuture<?>>(); long t = System.nanoTime();
        try (var many = Executors.newVirtualThreadPerTaskExecutor()) { for (int i = 0; i < 20; i++) all.add(CompletableFuture.runAsync(work, many).handle((v, e) -> e == null ? ok.incrementAndGet() : no.incrementAndGet())); all.forEach(CompletableFuture::join); }
        row(new int[]{24, 16, 10, 10}, name, most.get() + "개", ok + "개", no + "개", "%.1f초".formatted((System.nanoTime() - t) / 1e9));
    }
    public static void main(String[] args) {
        try (var app = new AnnotationConfigApplicationContext(Config.class)) {
            var p = app.getBean(Points.class); String end = attempt(() -> { p.again(); return "됨"; });
            var real = (Points) org.springframework.aop.support.AopUtils.getTargetClass(p).cast(org.springframework.aop.framework.AopProxyUtils.getSingletonTarget(p));
            say("[@Retryable(maxRetries = 2)] 부른 횟수 %d번, 마지막은 %s\n", real.calls.get(), end);
            row(new int[]{24, 16, 10, 10}, "스무 개가 한꺼번에", "가장 많이 함께", "됨", "거절", "모두 끝난 때");
            twenty("기본: 줄을 서요", p, real.most, p::waits); twenty("REJECT: 거절해요", p, real.most, p::rejects);
        }
    }
}

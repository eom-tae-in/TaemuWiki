package lab;

import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

/** 요청 하나가 연결 두 개를 쓰면, 풀이 작을 때 서로를 기다리다 모두 실패해요. */
@Configuration @EnableAutoConfiguration @Import({NeedTwo.Approve.class, NeedTwo.Audit.class})
public class NeedTwo {
    // #region two
    @Service
    static class Audit {
        final JdbcClient jdbc;
        Audit(JdbcClient jdbc) { this.jdbc = jdbc; }
        @Transactional(propagation = Propagation.REQUIRES_NEW)   // 연결을 하나 더 빌려요
        void write() { jdbc.sql("SELECT 1").query(Integer.class).single(); }
    }
    @Service
    static class Approve {
        final Audit audit;
        Approve(Audit audit) { this.audit = audit; }
        @Transactional                                           // 이미 하나를 쥐었어요
        void approve(CyclicBarrier bothHoldOne) throws Exception {
            bothHoldOne.await(2, TimeUnit.SECONDS);
            audit.write();
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        for (int size : new int[]{2, 3}) {
            System.out.println("연결 " + size + "개, 동시 요청 2건");
            Lab.both(NeedTwo.class, (app, lab) -> {
                var service = app.getBean(Approve.class); var gate = new CyclicBarrier(2);
                Callable<String> request = () -> {
                    long t = System.nanoTime();
                    String result = Lab.outcome(() -> { service.approve(gate); return 0; });
                    return "%s (%.1f초)".formatted(result, (System.nanoTime() - t) / 1e9);
                };
                try (var pool = Executors.newFixedThreadPool(2)) {
                    var a = pool.submit(request); var b = pool.submit(request);
                    Lab.say("요청 하나: %s", a.get(10, TimeUnit.SECONDS)); Lab.say("다른 하나: %s", b.get(10, TimeUnit.SECONDS));
                    Lab.must(a.get().startsWith("성공") == (size == 3), "연결 " + size + "개");
                }
            }, "spring.datasource.hikari.maximum-pool-size=" + size, "spring.datasource.hikari.minimum-idle=" + size);
        }
    }
}

package lab;

import com.zaxxer.hikari.HikariDataSource;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** 풀을 여러 모습으로 써 봐요.  java -jar app.jar inside|outside|size|quiet|wall|two|leak */
@SpringBootApplication
public class App implements CommandLineRunner {
    @Autowired HikariDataSource pool;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;

    public static void main(String[] args) {
        try { Wall.open(); } catch (Exception e) { throw new IllegalStateException(e); }
        SpringApplication.run(App.class, args);
    }

    @Override public void run(String... args) throws Exception {
        db.queryForObject("select 1", Integer.class);                            // 풀을 미리 채워요
        while (pool.getHikariPoolMXBean().getTotalConnections() < pool.getMaximumPoolSize()) Thread.sleep(20);
        switch (args[0]) {
            case "inside" -> together(20, i -> tx.executeWithoutResult(t -> { order(); callPay(); }));
            case "outside" -> together(20, i -> { tx.executeWithoutResult(t -> order()); callPay(); });
            case "size" -> size();
            case "quiet" -> {
                db.execute("set global wait_timeout = 3");                       // 새 연결부터 3초 쉬면 DB가 끊어요
                pool.getHikariPoolMXBean().softEvictConnections();
                Thread.sleep(500); ask("바로"); Thread.sleep(5_000); ask("5초 쉰 뒤"); ask("그다음");
                db.execute("set global wait_timeout = 28800");
            }
            case "wall" -> { ask("평소"); Wall.forget(); Thread.sleep(1_000); ask("방화벽이 잊은 뒤"); ask("그다음"); }
            case "two" -> together(4, i -> tx.executeWithoutResult(t -> { order(); nap(200); borrowOneMore(); }));
            case "leak" -> { pool.getConnection(); nap(3_000); }                 // 빌리고 안 돌려줘요
        }
        System.exit(0);
    }

    void order() { db.update("insert into orders(item) values ('bike')"); }

    void callPay() { nap(1_000); }                                              // 결제 회사가 1초 만에 답한다고 쳐요

    void borrowOneMore() {
        try (var c = pool.getConnection()) { c.isValid(1); }
        catch (java.sql.SQLException e) { throw new IllegalStateException(e.getMessage()); }
    }

    void ask(String name) {
        long t = System.nanoTime();
        String end;
        try { end = "답 " + db.queryForObject("select 1", Integer.class); } catch (Exception e) { end = last(e); }
        System.out.printf("%s: %,dms, %s%n", name, ms(t), end);
    }

    /** 손님 64명이 5초 동안 CPU를 쓰는 조회를 쉬지 않고 부탁해요. */
    void size() throws Exception {
        var done = new LongAdder(); var wait = new LongAdder(); var work = new LongAdder();
        long end = System.nanoTime() + 5_000_000_000L;
        try (var staff = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 64; i++) staff.submit((Callable<Void>) () -> {
                while (System.nanoTime() < end) {
                    long a = System.nanoTime();
                    try (var c = pool.getConnection(); var s = c.createStatement()) {
                        long b = System.nanoTime();
                        s.executeQuery("select benchmark(60000, md5('bike'))");
                        done.increment(); wait.add(b - a); work.add(System.nanoTime() - b);
                    }
                }
                return null;
            });
        }
        System.out.printf("연결 %3d개: 초당 %,4d건, 풀 앞 %,4dms + DB %,4dms%n", pool.getMaximumPoolSize(),
                done.sum() / 5, wait.sum() / done.sum() / 1_000_000, work.sum() / done.sum() / 1_000_000);
    }

    interface Job { void run(int i) throws Exception; }

    static void together(int n, Job job) throws Exception {
        long t = System.nanoTime();
        var ok = new LongAdder(); var why = new ConcurrentSkipListSet<String>();
        try (var staff = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < n; i++) { int me = i; staff.submit(() -> { try { job.run(me); ok.increment(); } catch (Exception e) { why.add(last(e)); } }); }
        }
        System.out.printf("%d건 가운데 %d건 성공, 모두 %,dms%n", n, ok.sum(), ms(t));
        why.forEach(System.out::println);
    }

    static void nap(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }
    static long ms(long from) { return (System.nanoTime() - from) / 1_000_000; }
    static String last(Throwable t) { return t.getCause() == null ? t.getMessage() : last(t.getCause()); }
}

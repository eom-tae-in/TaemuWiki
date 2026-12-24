package lab;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 5부 실습이 함께 쓰는 도구예요. 같은 프로그램을 두 DB에서 차례로 실행하고, 연결과 트랜잭션을 눈에 보이게 적어요. */
public class Lab {
    static final Map<String, String> DBS = new LinkedHashMap<>();
    static { DBS.put("mysql", "MySQL 8.4"); DBS.put("postgres", "PostgreSQL 17"); }

    interface Body { void run(ConfigurableApplicationContext app, Lab lab) throws Exception; }

    /** 두 DB에서 차례로: 스프링을 새로 켜고, 표를 새로 만들고, 실험을 해요. */
    static void both(Class<?> config, Body body, String... properties) throws Exception {
        for (String db : DBS.keySet()) {
            System.out.println("[" + DBS.get(db) + "]");
            try (var app = new SpringApplicationBuilder(config).profiles(db)
                    .run(Stream.concat(Stream.of("spring.config.name=lab"), Arrays.stream(properties)).map(p -> "--" + p).toArray(String[]::new))) {
                var lab = new Lab(db, app.getBean(JdbcClient.class));
                lab.reset("schema.sql");
                body.run(app, lab);
            }
        }
    }

    final String db; final JdbcClient jdbc;
    private final Map<Long, String> connections = new ConcurrentHashMap<>();
    Lab(String db, JdbcClient jdbc) { this.db = db; this.jdbc = jdbc; }
    boolean mysql() { return db.equals("mysql"); }

    void reset(String file) throws Exception {
        String text = Files.readString(Path.of(System.getProperty("moduta.sql"), file)).replaceAll("(?m)--.*$", "");
        for (String s : text.split(";\\s*(\\n|$)")) if (!s.isBlank()) jdbc.sql(s.strip()).update();
    }

    /** 지금 쓰는 DB 연결. 처음 본 순서대로 1, 2, 3으로 불러요. */
    synchronized String connection() {
        long id = jdbc.sql(mysql() ? "SELECT CONNECTION_ID()" : "SELECT pg_backend_pid()").query(Long.class).single();
        return connections.computeIfAbsent(id, k -> "연결 " + (connections.size() + 1));
    }
    String where() {
        boolean tx = TransactionSynchronizationManager.isActualTransactionActive();
        return "%s · %s · %s".formatted(Thread.currentThread().getName(), tx ? "트랜잭션 있음" : "트랜잭션 없음", connection());
    }
    String bike(String id) {
        return jdbc.sql("SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id=?").param(id)
                .query((r, i) -> (r.getString(1).equals("HELD") ? "사용 불가·" : "사용 가능·") + r.getInt(2)).single();
    }
    int approvals() { return jdbc.sql("SELECT COUNT(*) FROM approval").query(Integer.class).single(); }

    static void say(String format, Object... args) { System.out.printf("  " + format + "%n", args); }
    static void must(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    /** 실패하는 것까지가 실험일 때: 던져진 예외의 이름과 뿌리를 짧게 돌려줘요. */
    static String outcome(Callable<?> work) {
        try { work.call(); return "성공"; }
        catch (Throwable e) { return e.getClass().getSimpleName(); }
    }
}

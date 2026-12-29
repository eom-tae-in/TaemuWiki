import com.sun.net.httpserver.*;
import com.zaxxer.hikari.*;
import java.net.InetSocketAddress;
import java.sql.*;
import java.util.concurrent.*;

/** Pod 안에서 도는 작은 승인 서버예요. 인스턴스 하나에 DB 풀 하나, 풀의 상한은 POOL_MAX(기본 20)예요. */
public class Rental {
    static volatile boolean ready = false;
    static String env(String name, String other) { return System.getenv().getOrDefault(name, other); }

    static void answer(HttpExchange ex, int status, String body) {
        try (ex) { byte[] b = body.getBytes("UTF-8"); ex.sendResponseHeaders(status, b.length); ex.getResponseBody().write(b); }
        catch (java.io.IOException e) { /* 손님이 먼저 끊었어요 */ }
    }

    public static void main(String[] args) throws Exception {
        Thread.sleep(Long.parseLong(env("WARMUP_MS", "3000")));                  // 켜지는 데 걸리는 시간
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl(env("DB_URL", "jdbc:postgresql://localhost:5432/lab"));
        c.setUsername("app"); c.setPassword(env("DB_PASSWORD", "lab"));            // 관리자가 아닌 사용자
        c.setMaximumPoolSize(Integer.parseInt(env("POOL_MAX", "20")));
        c.setConnectionTimeout(3000);
        c.addDataSourceProperty("ApplicationName", "rental");
        c.setInitializationFailTimeout(-1);                                       // DB가 거절해도 앱은 켜져요
        HikariDataSource pool = new HikariDataSource(c);

        HttpServer s = HttpServer.create(new InetSocketAddress(8080), 1000);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/live", ex -> answer(ex, 200, "살아 있음"));
        s.createContext("/ready", ex -> answer(ex, ready ? 200 : 503, ready ? "받을 준비됨" : "아직"));
        s.createContext("/version", ex -> answer(ex, 200, env("VERSION", "v1") + " " + env("HOSTNAME", "?")));
        // region work
        s.createContext("/approve", ex -> {
            boolean hot = "hot".equals(ex.getRequestURI().getQuery());
            try (Connection db = pool.getConnection(); Statement q = db.createStatement()) {
                if (hot) {                                                       // 모두가 같은 합계 행을 고쳐요
                    db.setAutoCommit(false);
                    q.executeUpdate("update region_total set held = held + 1 where tenant_id = 'A'");
                    q.execute("select pg_sleep(0.002)");
                    db.commit();
                } else q.execute("select pg_sleep(0.02)");                       // 서로 부딪히지 않는 일
                answer(ex, 201, "R");
            } catch (SQLException e) { answer(ex, 503, e.getMessage()); }
        });
        // endregion
        s.start();
        ready = true;

        // region shutdown
        if (env("GRACEFUL", "true").equals("true")) Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            ready = false;                                                       // 새 손님을 그만 보내 달라고 알려요
            try { Thread.sleep(5000); } catch (InterruptedException e) { return; }  // 알림이 퍼질 때까지 계속 받아요
            s.stop(5);                                                           // 받은 일은 끝내고
            pool.close();                                                        // 연결을 돌려줘요
        }));
        // endregion
    }
}

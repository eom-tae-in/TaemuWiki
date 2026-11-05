package pool;

import java.io.PrintWriter;
import java.lang.reflect.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * 실습용 커넥션 풀. HikariCP가 하는 일의 뼈대만 담았어요.
 *   빌려주기/돌려받기(close = 반납) · 대기 시간 한도 · 반납 때 상태 되돌리기 · 오래 쉰 연결 검사(isValid)
 *   · 수명 만료 교체 · 치명적 오류를 낸 연결 버리기 · 누수 의심 경고
 * 실제 HikariCP의 ConcurrentBag(스레드별 목록 + 넘겨주기 큐), 미리 만든 프록시 클래스, 관리 스레드(housekeeper) 같은 최적화는 없어요.
 */
public final class MiniPool implements DataSource, AutoCloseable {
    @FunctionalInterface public interface Factory { Connection open() throws SQLException; }

    public static final class Config {
        public String name = "mini";
        public Factory factory;
        public int maxSize = 10, prefill = 0;                       // prefill: 시작할 때 미리 만들 개수
        public long connectionTimeoutMs = 30_000;                   // 빌리려고 기다리는 최대 시간
        public long maxLifetimeMs = 1_800_000;                      // 연결 하나의 최대 수명
        public long aliveBypassMs = 500;                            // 이보다 오래 쉰 연결만 빌려줄 때 검사
        public long leakDetectionMs = 0;                            // 0이면 끔
        public boolean validate = true, resetOnReturn = true;
    }

    private final class Entry {
        final Connection raw;
        final int id, defaultIsolation;
        final long createdAt = System.nanoTime();
        volatile long lastReturned = System.nanoTime();
        volatile boolean broken;
        Entry(Connection raw, int id) throws SQLException { this.raw = raw; this.id = id; this.defaultIsolation = raw.getTransactionIsolation(); }
    }

    private final Config cfg;
    private final LinkedBlockingDeque<Entry> idle = new LinkedBlockingDeque<>();
    private final AtomicInteger total = new AtomicInteger(), waiting = new AtomicInteger(), seq = new AtomicInteger();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "pool-leak-timer"); t.setDaemon(true); return t; });
    public final List<String> events = Collections.synchronizedList(new ArrayList<>());     // 풀이 한 일: 교체, 검사 실패, 되돌림, 누수 의심
    public final AtomicLong created = new AtomicLong();

    public MiniPool(Config cfg) throws SQLException {
        this.cfg = cfg;
        for (int i = 0; i < cfg.prefill; i++) { total.incrementAndGet(); idle.offerLast(create()); }
    }

    private static long ns(long ms) { return TimeUnit.MILLISECONDS.toNanos(ms); }

    @Override
    public Connection getConnection() throws SQLException {
        long start = System.nanoTime(), deadline = start + ns(cfg.connectionTimeoutMs);
        waiting.incrementAndGet();
        try {
            while (true) {
                Entry e = idle.pollFirst();                                   // 가장 최근에 반납된 것부터(LIFO)
                if (e == null && reserve()) e = create();                     // 빈자리가 있으면 새로 만들어요
                if (e == null) {
                    long left = deadline - System.nanoTime();
                    if (left <= 0) throw timeout(start);
                    e = idle.pollFirst(Math.min(left, ns(20)), TimeUnit.NANOSECONDS);   // 조금씩 나눠 기다리며 빈자리도 다시 봐요
                    if (e == null) continue;
                }
                if (System.nanoTime() - e.createdAt > ns(cfg.maxLifetimeMs)) { retire(e, "수명 만료"); continue; }
                if (cfg.validate && System.nanoTime() - e.lastReturned > ns(cfg.aliveBypassMs) && !e.raw.isValid(5)) { retire(e, "검사 실패(isValid=false)"); continue; }
                return lease(e);
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new SQLException("연결을 기다리다 인터럽트됨", "08001", ie);
        } finally {
            waiting.decrementAndGet();
        }
    }

    private boolean reserve() {
        for (int t; (t = total.get()) < cfg.maxSize; ) if (total.compareAndSet(t, t + 1)) return true;
        return false;
    }

    private Entry create() throws SQLException {
        try {
            Entry e = new Entry(cfg.factory.open(), seq.incrementAndGet());
            created.incrementAndGet();
            return e;
        } catch (SQLException | RuntimeException ex) {
            total.decrementAndGet();
            throw ex;
        }
    }

    private void retire(Entry e, String why) {
        events.add("연결 #" + e.id + " 버림: " + why);
        try { e.raw.close(); } catch (SQLException ignored) { }
        total.decrementAndGet();
    }

    private SQLTransientConnectionException timeout(long start) {
        return new SQLTransientConnectionException(String.format("%s - 연결을 얻지 못했어요, %dms 기다림 (%s)",
                cfg.name, (System.nanoTime() - start) / 1_000_000, stats()), "08001");
    }

    public String stats() {
        int t = total.get(), i = idle.size();
        return "전체 " + t + ", 사용 중 " + (t - i) + ", 쉬는 중 " + i + ", 대기 " + waiting.get();
    }

    // ── 빌려준 연결 = 진짜 연결을 감싼 프록시. close()는 닫지 않고 반납해요 ──────────────
    private Connection lease(Entry e) {
        AtomicBoolean returned = new AtomicBoolean();
        boolean[] touchedIsolation = { false };
        ScheduledFuture<?> leak = null;
        if (cfg.leakDetectionMs > 0) {
            Exception where = new Exception("빌려 간 곳");
            leak = timer.schedule(() -> {
                if (!returned.get()) events.add("누수 의심: 연결 #" + e.id + "이 " + cfg.leakDetectionMs + "ms 넘게 반납되지 않음, 빌려 간 곳 " + caller(where));
            }, cfg.leakDetectionMs, TimeUnit.MILLISECONDS);
        }
        ScheduledFuture<?> leakTask = leak;
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] { Connection.class }, (p, m, a) -> {
            switch (m.getName()) {
                case "close": if (returned.compareAndSet(false, true)) { if (leakTask != null) leakTask.cancel(false); giveBack(e, touchedIsolation[0]); } return null;
                case "isClosed": return returned.get();
                case "toString": return "Pooled[#" + e.id + "]";
                case "hashCode": return System.identityHashCode(p);
                case "equals": return p == a[0];
                case "unwrap": return e.raw;
            }
            if (returned.get()) throw new SQLException("이미 반납한 연결이에요", "08003");
            if (m.getName().equals("setTransactionIsolation")) touchedIsolation[0] = true;
            try {
                return m.invoke(e.raw, a);
            } catch (InvocationTargetException ite) {
                if (ite.getCause() instanceof SQLException se && fatal(se)) e.broken = true;   // 선이 끊긴 연결은 반납 때 버려요
                throw ite.getCause();
            }
        });
    }

    private static boolean fatal(SQLException se) {
        String s = se.getSQLState();
        return s != null && (s.startsWith("08") || s.equals("57P01") || s.equals("57P02") || s.equals("57P03"));
    }

    private void giveBack(Entry e, boolean touchedIsolation) {
        if (e.broken) { retire(e, "치명적 오류를 낸 연결"); return; }
        if (cfg.resetOnReturn) {
            try {
                if (!e.raw.getAutoCommit()) { e.raw.rollback(); e.raw.setAutoCommit(true); events.add("연결 #" + e.id + " 반납: 커밋 안 된 트랜잭션 롤백, autoCommit=true로 되돌림"); }
                if (touchedIsolation) e.raw.setTransactionIsolation(e.defaultIsolation);
            } catch (SQLException ex) { retire(e, "되돌리기 실패 " + ex.getSQLState()); return; }
        }
        e.lastReturned = System.nanoTime();
        idle.offerFirst(e);
    }

    private static String caller(Exception where) {
        for (StackTraceElement f : where.getStackTrace()) {
            String c = f.getClassName();
            if (!c.startsWith("pool.") && !c.startsWith("jdk.") && !c.startsWith("java.") && !c.startsWith("com.sun.")) return f.toString();
        }
        return "?";
    }

    @Override
    public void close() {
        for (Entry e; (e = idle.pollFirst()) != null; ) { try { e.raw.close(); } catch (SQLException ignored) { } total.decrementAndGet(); }
        timer.shutdownNow();
    }

    // ── DataSource의 나머지(실습에선 안 써요) ────────────────────────────────────
    @Override public Connection getConnection(String u, String p) throws SQLException { throw new SQLFeatureNotSupportedException(); }
    @Override public PrintWriter getLogWriter() { return null; }
    @Override public void setLogWriter(PrintWriter out) { }
    @Override public void setLoginTimeout(int seconds) { }
    @Override public int getLoginTimeout() { return 0; }
    @Override public Logger getParentLogger() throws SQLFeatureNotSupportedException { throw new SQLFeatureNotSupportedException(); }
    @Override public <T> T unwrap(Class<T> iface) throws SQLException { if (iface.isInstance(this)) return iface.cast(this); throw new SQLException("unwrap 불가"); }
    @Override public boolean isWrapperFor(Class<?> iface) { return iface.isInstance(this); }
}

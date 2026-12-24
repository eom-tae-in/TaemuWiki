package lab;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 실험마다 새 Redis를 하나 켜고, 끝나면 지워요. 이미 쓰고 있는 Redis에는 붙지 않아요.
 * 이 책의 실습 코드가 함께 쓰는 도우미예요. 도커가 필요해요.
 */
public final class Lab implements AutoCloseable {
    private static final java.util.logging.Logger QUIET = java.util.logging.Logger.getLogger("io.lettuce");
    static { QUIET.setLevel(java.util.logging.Level.SEVERE); }
    public static final String IMAGE = "redis:8.2.13";
    public final String container;
    public final int port;
    private final RedisClient client;
    private RedisCommands<String, String> first;

    private Lab(String container, int port) {
        this.container = container;
        this.port = port;
        this.client = RedisClient.create(RedisURI.create("127.0.0.1", port));
    }

    /** 저장을 끈 일회용 서버를 켜요. options는 redis-server 뒤에 그대로 붙어요. */
    public static Lab redis(String... options) {
        var cmd = new ArrayList<>(List.of("docker", "run", "-d", "--rm", "-p", "127.0.0.1::6379", IMAGE,
                "redis-server", "--save", "", "--appendonly", "no"));
        cmd.addAll(List.of(options));
        return ready(sh(cmd.toArray(String[]::new)).strip());
    }
    /** 백업한 RDB 파일로 새 서버를 켜요. 원래 서버와 파일에는 손대지 않아요. */
    public static Lab from(java.nio.file.Path rdb) {
        String id = sh("docker", "create", "--rm", "-p", "127.0.0.1::6379", IMAGE,
                "redis-server", "--save", "", "--appendonly", "no").strip();
        sh("docker", "cp", rdb.toString(), id + ":/data/dump.rdb");
        sh("docker", "start", id);
        return ready(id);
    }
    private static Lab ready(String id) {
        String bound = sh("docker", "port", id, "6379/tcp").lines().findFirst().orElseThrow();
        for (int i = 0; i < 100; i++) {
            if (sh("docker", "exec", id, "redis-cli", "PING").strip().equals("PONG"))
                return new Lab(id, Integer.parseInt(bound.substring(bound.lastIndexOf(':') + 1)));
            pause(50);
        }
        throw new IllegalStateException("Redis가 준비되지 않았어요");
    }

    /** 대표 연결. 여러 스레드가 함께 써도 돼요. */
    public synchronized RedisCommands<String, String> cmd() {
        if (first == null) first = connect().sync();
        return first;
    }

    /** 새 연결. WATCH, 구독, 블로킹 명령처럼 혼자 써야 할 때 만들어요. */
    public StatefulRedisConnection<String, String> connect() {
        return client.connect();
    }

    public RedisClient client() { return client; }

    /** 컨테이너 안의 redis-cli로 확인해요. 자바 쪽 변환이 끼지 않은 값이에요. */
    public String cli(String... args) {
        var cmd = new ArrayList<>(List.of("docker", "exec", container, "redis-cli"));
        cmd.addAll(List.of(args));
        return sh(cmd.toArray(String[]::new)).strip();
    }

    @Override public void close() {
        client.shutdown(0, 1, TimeUnit.SECONDS);              // 열어 둔 연결도 함께 닫혀요
        sh("docker", "stop", "-t", "1", container);
    }

    // ---- 여럿이 함께 부르기 ----

    /** n개를 한꺼번에 돌리고 결과를 모두 모아요. 오류도 버리지 않고 글자로 돌려줘요. */
    public static List<String> together(int n, Callable<?> work) throws Exception {
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var jobs = new ArrayList<Future<String>>();
            for (int i = 0; i < n; i++) jobs.add(pool.submit(() -> told(work)));
            var out = new ArrayList<String>();
            for (var j : jobs) out.add(j.get(60, TimeUnit.SECONDS));
            return out;
        }
    }

    public static String told(Callable<?> work) {
        try { return String.valueOf(work.call()); }
        catch (Throwable t) {
            while (t.getCause() != null) t = t.getCause();
            return "오류 " + t.getClass().getSimpleName();
        }
    }

    // ---- 확인과 출력 ----

    /** 기대와 다르면 멈춰요. 실험이 끝까지 돌았다면 모두 맞았다는 뜻이에요. */
    public static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("기대와 달라요: " + what);
    }
    public static void check(Object expected, Object actual, String what) {
        if (!java.util.Objects.equals(expected, actual))
            throw new AssertionError("기대와 달라요: " + what + " (기대 " + expected + ", 실제 " + actual + ")");
    }
    public static void say(String format, Object... args) { System.out.printf(format + "%n", args); }

    /** 한글은 두 칸으로 세어 너비를 맞춰요. */
    public static String pad(String s, int width) {
        int w = s.chars().map(c -> c >= 0x1100 ? 2 : 1).sum();
        return s + " ".repeat(Math.max(0, width - w));
    }

    public static void pause(long ms) {
        try { Thread.sleep(ms); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
    }

    public static String sh(String... cmd) {
        try {
            var p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            var out = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            p.waitFor();
            return out;
        } catch (Exception e) { throw new IllegalStateException(String.join(" ", cmd), e); }
    }

    // ---- 정말로 죽거나 멈추는 프로세스 ----

    /** 같은 클래스 묶음으로 자바 프로세스를 하나 더 띄워요. 죽이거나 멈춰 볼 때 써요. */
    public static Process child(Class<?> main, Object... args) {
        var cmd = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"),
                "-XX:TieredStopAtLevel=1", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
                "-cp", System.getProperty("java.class.path"), main.getName()));
        for (Object a : args) cmd.add(String.valueOf(a));
        try { return new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start(); }
        catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }
    /** 끝날 때까지 기다렸다가 "종료 코드: 출력"을 돌려줘요. */
    public static String ended(Process p) throws Exception {
        var out = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).strip();
        return p.waitFor() + ": " + out;
    }
    /** 지금 이 프로세스를 그 자리에서 없애요. finally도 돌지 않아요. */
    public static void die() { Runtime.getRuntime().halt(137); }

    private Lab() { throw new UnsupportedOperationException(); }
}

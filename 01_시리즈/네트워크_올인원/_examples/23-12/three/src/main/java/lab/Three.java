package lab;

import com.zaxxer.hikari.*;
import io.lettuce.core.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;

/** 세 저장소를 같은 조건에서 견줘요. 설정은 모두 기본값이에요(DB의 풀만 10개로 적었는데 그것도 기본값이에요).
 *  three open                처음 한 번, 그다음 한 번, 100명이 한꺼번에: 걸린 시간과 연결의 수
 *  three watch redis 초 [tuned]   0.2초마다 하나씩 부르며 언제 막히고 언제 다시 되는지. redis 대신 kafka나 db. tuned를 붙이면 끊김을 5초 안에 알게 고친 설정 */
class Three {
    interface Store extends AutoCloseable { void once() throws Exception; }
    static final Map<String, Integer> PORT = Map.of("redis", 6379, "kafka", 9092, "db", 3306);
    static long t0 = System.nanoTime(); static double now() { return (System.nanoTime() - t0) / 1e9; }

    static boolean tuned;
    static Store open(String name) throws Exception {
        switch (name) {
            case "redis" -> { var c = RedisClient.create("redis://redis");
                if (tuned) { c.setOptions(ClientOptions.builder().socketOptions(SocketOptions.builder().tcpUserTimeout(SocketOptions.TcpUserTimeoutOptions.builder().enable().tcpUserTimeout(Duration.ofSeconds(5)).build()).build()).build()); }
                var on = c.connect(); if (tuned) on.setTimeout(Duration.ofSeconds(1));
                return new Store() { public void once() { on.sync().get("bike:7"); } public void close() { c.shutdown(0, 1, TimeUnit.SECONDS); } }; }
            case "kafka" -> { var m = new HashMap<String, Object>(Map.of("bootstrap.servers", "kafka1:9092"));
                if (tuned) { m.put("request.timeout.ms", 5000); m.put("delivery.timeout.ms", 30000); }
                var p = new KafkaProducer<>(m, new StringSerializer(), new StringSerializer());
                return new Store() { public void once() throws Exception { p.send(new ProducerRecord<>("rent", "7번 빌림")).get(); } public void close() { p.close(Duration.ZERO); } }; }
            default -> { var h = new HikariDataSource(); h.setJdbcUrl("jdbc:mariadb://db/shop?user=app&password=pw"); h.setMaximumPoolSize(10);
                if (tuned) { h.setJdbcUrl(h.getJdbcUrl() + "&socketTimeout=5000"); h.setValidationTimeout(1000); }
                return new Store() { public void once() throws Exception { try (var c = h.getConnection(); var s = c.createStatement(); var r = s.executeQuery("SELECT 1")) { r.next(); } } public void close() { h.close(); } }; }
        }
    }

    /** 지금 열려 있는 TCP 연결의 수. 리눅스가 보여 주는 표에서 상대의 포트를 세요 */
    static long conns(int port) throws Exception {
        String end = String.format(":%04X", port); long n = 0;
        for (var f : List.of("/proc/net/tcp", "/proc/net/tcp6")) if (Files.exists(Path.of(f))) for (var l : Files.readAllLines(Path.of(f))) { var w = l.trim().split("\\s+"); if (w[2].endsWith(end) && w[3].equals("01")) n++; }
        return n;
    }

    static double ms(Callable<?> c) throws Exception { long t = System.nanoTime(); c.call(); return (System.nanoTime() - t) / 1e6; }

    public static void main(String[] a) throws Exception { if (a[0].equals("open")) all(); else { tuned = a.length > 3; watch(a[1], Double.parseDouble(a[2])); } System.exit(0); }

    static void all() throws Exception {
        for (var name : List.of("redis", "kafka", "db")) {
            for (int i = 0; i < 3; i++) try (var s = open(name)) { for (int k = 0; k < 20; k++) s.once(); }        // 자바가 코드를 읽어 들이는 시간을 빼려고 미리 돌려요
            Thread.sleep(500); var box = new Store[1];
            double first = ms(() -> { box[0] = open(name); box[0].once(); return 0; }), next = 0; for (int i = 0; i < 20; i++) next += ms(() -> { box[0].once(); return 0; }) / 20;
            Thread.sleep(1000); long quiet = conns(PORT.get(name));
            double many = ms(() -> { try (var pool = Executors.newVirtualThreadPerTaskExecutor()) { for (int i = 0; i < 100; i++) pool.submit(() -> { box[0].once(); return 0; }); } return 0; });
            System.out.printf("%-6s 여는 것까지 처음 %4.0fms  그다음 %4.1fms  100명이 한꺼번에 %4.0fms  연결 %d개%n", name, first, next, many, Math.max(quiet, conns(PORT.get(name))));
            box[0].close();
        }
    }

    record Shot(double at, double took, String bad) { }
    static void watch(String name, double secs) throws Exception {
        var s = open(name); for (int i = 0; i < 20; i++) s.once();
        var done = new ConcurrentSkipListMap<Double, Shot>(); var going = new ConcurrentSkipListSet<Double>(); t0 = System.nanoTime();
        while (now() < secs) { double at = now(); going.add(at);
            Thread.startVirtualThread(() -> { String bad = null; try { s.once(); } catch (Throwable e) { while (e.getCause() != null) e = e.getCause(); bad = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage()).lines().findFirst().orElse(""); } done.put(at, new Shot(at, now() - at, bad)); going.remove(at); });
            Thread.sleep(200); }
        var bad = new TreeMap<String, Integer>(); int late = 0; double worst = 0, from = -1, to = -1;
        for (var x : done.values()) { if (x.bad != null) bad.merge(x.bad, 1, Integer::sum); else if (x.took > 0.5) { late++; worst = Math.max(worst, x.took); } if (x.bad != null || x.took > 0.5) { if (from < 0) from = x.at; to = x.at + (x.bad == null ? 0 : 0.2); } }
        var left = new ArrayList<>(going); for (double at : left) { if (from < 0 || at < from) from = at; }
        double ok = -1; for (var x : done.values()) if (x.bad == null && x.took <= 0.5 && x.at > from && from >= 0) { ok = x.at; break; }
        System.out.printf("%-6s 부른 것 %d번: 바로 됨 %d번, 0.5초 넘게 걸려 됨 %d번(가장 긴 것 %.1f초), 실패 %d번, 아직 답이 없음 %d번%n", name, done.size() + left.size(), done.size() - late - bad.values().stream().mapToInt(x -> x).sum(), late, worst, bad.values().stream().mapToInt(x -> x).sum(), left.size());
        if (from >= 0) System.out.printf("       %.1f초부터 막힘, %s%n", from, ok < 0 ? "끝까지 다시 안 됨" : String.format("%.1f초 뒤 다시 바로 됨", ok - from));
        bad.forEach((k, v) -> System.out.println("       실패 " + v + "번  " + k));
    }
}

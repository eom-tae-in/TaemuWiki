package lab;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

import static lab.Lab.*;

/** 주 노드 하나, 복제본 하나, Sentinel 여럿(보통 셋). 컨테이너 하나 안에서 프로세스로 켜요. 안팎의 포트 번호가 같아요. */
public final class Sentinels implements AutoCloseable {
    public static final String NAME = "lab05";
    public final int[] redis, sentinel; private final Box box;

    /** options는 두 Redis에 함께 붙어요. */
    public Sentinels(int quorum, String... options) { this(3, quorum, options); }
    public Sentinels(int watchers, int quorum, String... options) {
        box = new Box(2 + watchers); redis = Arrays.copyOf(box.ports, 2); sentinel = Arrays.copyOfRange(box.ports, 2, 2 + watchers);
        box.redis(redis[0], options); box.redis(redis[1], Box.with(options, "--replicaof", "127.0.0.1 " + redis[0]));
        waitFor(() -> cli(redis[1], "INFO", "replication").contains("master_link_status:up"), "복제가 이어져요");
        for (int p : sentinel) {
            String conf = """
                    port %d
                    protected-mode no
                    sentinel announce-ip 127.0.0.1
                    sentinel monitor %s 127.0.0.1 %d %d
                    sentinel down-after-milliseconds %s 1000
                    sentinel failover-timeout %s 6000
                    """.formatted(p, NAME, redis[0], quorum, NAME, NAME);
            box.run("sh", "-c", "printf '" + conf.replace("\n", "\\n") + "' > /tmp/" + p + ".conf");
            box.detached("redis-sentinel", "/tmp/" + p + ".conf", "--pidfile", "/tmp/" + p + ".pid", "--logfile", "/tmp/" + p + ".log");
        }
        for (int p : sentinel) waitFor(() -> {
            String m = cli(p, "SENTINEL", "MASTER", NAME).replace("\n", " ");
            return m.contains("num-slaves 1 ") && m.contains("num-other-sentinels " + (watchers - 1) + " ");
        }, "서로를 찾아요");
    }
    public static void waitFor(java.util.function.BooleanSupplier ok, String what) { Box.waitFor(ok, what); }
    public String cli(int port, String... args) { return box.cli(port, args); }
    /** KILL은 갑자기 죽이기, STOP과 CONT는 얼리고 풀기예요. */
    public void signal(int port, String sig) { box.signal(port, sig); }
    /** Sentinel이 지금 주 노드라고 말하는 포트. */
    public int primary(int fromSentinel) { return Integer.parseInt(cli(fromSentinel, "SENTINEL", "GET-MASTER-ADDR-BY-NAME", NAME).lines().skip(1).findFirst().orElse("0")); }

    public record Event(long at, int sentinel, String what) { }
    private static final Pattern LINE = Pattern.compile("^\\d+:X (\\d+ \\w+ \\d+ [\\d:.]+) . ([+-][\\w-]+)(.*)$");
    /** Sentinel들의 기록에서 이 시각(밀리초) 뒤의 일을 순서대로 모아요. */
    public List<Event> events(long after) {
        var all = new ArrayList<Event>(); var f = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm:ss.SSS", Locale.ENGLISH);
        for (int p : sentinel) box.run("cat", "/tmp/" + p + ".log").lines().forEach(l -> {
            var m = LINE.matcher(l); if (!m.find()) return;
            long at = LocalDateTime.parse(m.group(1), f).toInstant(ZoneOffset.UTC).toEpochMilli();
            if (at >= after) all.add(new Event(at, p, m.group(2) + m.group(3)));
        });
        all.sort(Comparator.comparingLong(Event::at)); return all;
    }
    @Override public void close() { box.close(); }
}

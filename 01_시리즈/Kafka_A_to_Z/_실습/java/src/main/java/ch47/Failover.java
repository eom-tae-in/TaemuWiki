package ch47;

import static lab.Lab.*;
import static lab.Sites.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.Collectors;
import lab.*;
import org.apache.kafka.clients.consumer.CloseOptions;
import org.apache.kafka.clients.producer.*;

/** G06: 반납이 계속 들어오는 중에 main을 통째로 잃어요. dr로 옮기고, 공백을 메우고, 원본과 원장을 맞춰 봐요. */
public class Failover {
    static final int RATE = 100;                                       // 초마다 반납 100건
    static Pg pg; static String topic, group;
    static volatile double lost, firstPaid, lastError; static final AtomicInteger replay = new AtomicInteger(), applied = new AtomicInteger();
    static double now() { return System.nanoTime() / 1e9; }
    static void mark(String what, Object... args) { say("%s%s", wide("%5.1f초".formatted(now() - lost), 10), what.formatted(args)); }

    /** 정한 클러스터로 편지함을 나르고, 그 클러스터에서 읽어 지급해요. 멈추라고 하면 둘 다 끝내요. */
    static final class Site implements AutoCloseable {
        final AtomicBoolean stop = new AtomicBoolean(); final List<Thread> threads = new ArrayList<>(); volatile double failingSince = -1;
        Site(String bs) {
            threads.add(new Thread(() -> relay(bs))); threads.add(new Thread(() -> pay(bs))); threads.forEach(t -> { t.setDaemon(true); t.start(); });
        }
        /** 안 보낸 편지를 순서대로 보내고, 답을 모두 받은 뒤에 "보냈음"으로 적어요. */
        void relay(String bs) {
            var p = producer("bootstrap.servers", bs, "linger.ms", 0, "request.timeout.ms", 1000, "delivery.timeout.ms", 1000, "max.block.ms", 1000);
            try (var db = pg.open()) {
                while (!stop.get()) try {
                    var letters = Pg.rows(db, "SELECT seq, event_id, record_key, body FROM outbox WHERE sent_at IS NULL ORDER BY seq LIMIT 200"); var answers = new ArrayList<Future<RecordMetadata>>();
                    for (String row : letters) { var f = row.split(" "); answers.add(p.send(new ProducerRecord<>(topic, 0, f[2], f[3]))); }
                    for (var a : answers) a.get();
                    if (letters.isEmpty()) Thread.sleep(20); else Pg.run(db, "UPDATE outbox SET sent_at = now() WHERE seq = ANY(?)", (Object) letters.stream().map(row -> Long.valueOf(row.split(" ")[0])).toArray(Long[]::new));
                    failingSince = -1;
                } catch (ExecutionException e) { if (failingSince < 0) failingSince = now(); }
            } catch (InterruptedException | org.apache.kafka.common.errors.InterruptException stopped) { Thread.interrupted();       // 멈추라고 하면 기다리던 답도 포기해요
            } catch (Exception e) { e.printStackTrace(); } finally { p.close(Duration.ofSeconds(1)); }
        }
        void pay(String bs) {
            var c = consumerAt(bs, group, "max.poll.records", 50);
            try (var db = pg.open()) {
                db.setAutoCommit(false); c.subscribe(List.of(topic));
                while (!stop.get()) try {
                    var batch = c.poll(Duration.ofMillis(100));
                    for (var r : batch) {
                        boolean paid = Rewards.apply(db, Rewards.Event.of(r)).equals("APPLIED"); db.commit(); (paid ? applied : replay).incrementAndGet();
                        if (bs.equals(DR) && paid && firstPaid == 0) firstPaid = now();
                    }
                    if (!batch.isEmpty()) c.commitSync(Duration.ofSeconds(1));
                } catch (org.apache.kafka.common.KafkaException retry) { }
            } catch (Exception e) { e.printStackTrace(); } finally { c.close(CloseOptions.timeout(Duration.ofSeconds(1))); }
        }
        @Override public void close() throws Exception { stop.set(true); threads.get(0).interrupt(); for (var t : threads) t.join(8000); }
    }

    /** 원본의 반납 가운데 dr 토픽에 없는 것 */
    static long back() throws Exception { var there = ids(DR); return pg.rows("SELECT event_id FROM outbox").stream().filter(id -> !there.contains(id)).count(); }
    static String mirrorPid() throws Exception { return java.nio.file.Files.readString(java.nio.file.Path.of(".runtime", System.getenv("KF_NAME") + "-mirror.env")).replaceAll("(?s).*MIRROR_PID=(\\d+).*", "$1"); }
    static Set<String> ids(String site) { return allAt(site, topic).stream().map(r -> r.value().split(",")[0]).collect(Collectors.toCollection(HashSet::new)); }

    public static void main(String[] args) throws Exception {
        topic = topic("returns", 1); group = group("rewards"); var stop = new AtomicBoolean();
        try (var db = new Pg("failover", "returns", "rewards")) {
            pg = db;
            var source = new Thread(() -> { try (var c = pg.open()) {            // 원본 DB는 dr 쪽에서도 닿는 곳에 있어요
                long next = System.nanoTime();
                for (int n = 1; !stop.get(); n++) {
                    c.setAutoCommit(false); Pg.run(c, "INSERT INTO ride VALUES ('A', ?, 'U1', 'B17', 'RETURNED', now())", "R" + n); Returns.put(c, topic, "E" + n, "A:R" + n, "E" + n + ",200"); c.commit();
                    next += 1_000_000_000L / RATE; Thread.sleep(Math.max(0, (next - System.nanoTime()) / 1_000_000));
                }
            } catch (Exception e) { e.printStackTrace(); } });
            var main = new Site(MAIN); source.start();
            await(60, "dr에도 쌓이기", () -> { try { return ids(DR).size() > 300 && savedAt(DR, group, topic) != null; } catch (Exception notYet) { return false; } });
            Thread.sleep(5000);

            new ProcessBuilder("kill", "-STOP", mirrorPid()).start().waitFor(); Thread.sleep(2000);      // 두 곳 사이의 망이 먼저 끊겨 베끼기가 멈췄다고 쳐요
            killMain(); lost = now(); say("%s%s", wide(" -2.0초", 10), "두 곳 사이의 망이 끊겨 베끼기가 멈춤"); mark("main이 통째로 멈춤");
            // #region decide
            await(60, "3초 동안 계속 실패", () ->
                    main.failingSince > 0 && now() - main.failingSince > 3);
            mark("보내기가 3초째 실패 → 옮기기로 결정");
            main.close(); copying(false);                         // 1. 옛 쪽의 앱과 베끼기를 먼저 끄고
            // #endregion
            mark("main의 앱과 베끼기를 끔");
            // #region gap
            var there = ids(DR);                                  // 2. 성공이라고 들었는데 dr에 없는 것을 찾아
            var said = pg.rows("SELECT event_id FROM outbox WHERE sent_at IS NOT NULL");
            var gap = said.stream().filter(id -> !there.contains(id)).toList();
            pg.run("UPDATE outbox SET sent_at = NULL WHERE event_id = ANY(?)",
                    (Object) gap.toArray(String[]::new));         // 보낼 편지로 되돌려요
            // #endregion
            mark("dr에 없는 사건 %d건을 다시 보낼 편지로 되돌림", gap.size());
            long unsafe = pg.number("SELECT count(*) FROM payout WHERE event_id = ANY(?)", (Object) gap.toArray(String[]::new));
            int before = replay.get();
            try (var dr = new Site(DR)) {                         // 3. 같은 앱을 dr 주소로 켜요
                await(60, "dr에서 첫 지급", () -> firstPaid > 0); say("%s%s", wide("%5.1f초".formatted(firstPaid - lost), 10), "dr에서 첫 지급");
                await(60, "따라잡기", () -> pg.number("SELECT count(*) FROM ride") - pg.number("SELECT count(*) FROM payout") < RATE / 5);
                mark("밀린 것까지 모두 지급"); double rto = now() - lost;
                Thread.sleep(3000); stop.set(true); source.join(); await(30, "남은 것", () -> pg.number("SELECT count(*) FROM ride") == pg.number("SELECT count(*) FROM payout")); Thread.sleep(1000);
                say("%n%s%s%s", wide("", 30), wide("목표", 12), "잰 값");
                say("%s%s%.0f초", wide("서비스가 돌아오기까지(RTO)", 30), wide("60초", 12), rto);
                say("%s%s%.1f초치 (%d건)", wide("dr에 없던 사건(RPO)", 30), wide("5초치", 12), gap.size() / (double) RATE, gap.size());
                say("%s%s%d건", wide("다시 보낸 뒤 남은 공백", 30), wide("0건", 12), back());
                say("%n반납 %d건 = 지급 %d건, 잔액 %,d점", pg.number("SELECT count(*) FROM ride"), pg.number("SELECT count(*) FROM payout"), pg.number("SELECT points FROM balance"));
                say("dr에서 다시 받았지만 지급하지 않은 것 %d건", replay.get() - before);
                say("공백이던 %d건 가운데 main이 죽기 전에 이미 지급한 것 %d건", gap.size(), unsafe);
            }
            // #region back
            bootMain(); var here = ids(MAIN); var now = ids(DR);
            say("%nmain이 다시 켜졌어요. 그대로 돌아가도 될까요?");
            say("  main에만 있는 사건 %d건, dr에만 있는 사건 %,d건",
                here.stream().filter(i -> !now.contains(i)).count(),
                now.stream().filter(i -> !here.contains(i)).count());
            // #endregion
            say("  main의 그룹 위치 %d, dr의 그룹 위치 %d", savedAt(MAIN, group, topic), savedAt(DR, group, topic));
        }
    }
}

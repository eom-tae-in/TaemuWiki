package ch46;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.*;
import lab.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.quota.*;

/** 통계 서비스가 옛 자료를 한꺼번에 쏟아부어요. 몫을 정하면 브로커가 그 앱의 답만 늦춰요. */
public class Quota {
    public static void main(String[] args) throws Exception {
        String pw = Secure.password(), bulk = Secure.password();
        try (var boss = Secure.boss()) {
            String topic = Secure.topic(boss, "pay", 1), big = Secure.topic(boss, "bulk", 3);
            Secure.user(boss, "returns", pw); Secure.user(boss, "stats", bulk);
            for (String u : List.of("returns", "stats")) Secure.allow(boss, Secure.rule(u, org.apache.kafka.common.resource.ResourceType.TOPIC, "lab06-", org.apache.kafka.common.resource.PatternType.PREFIXED, org.apache.kafka.common.acl.AclOperation.WRITE));
            say("%s%s%s%s", wide("", 24), wide("통계가 보낸 양", 18), wide("통계가 멈춰 있던 시간", 24), "반납의 p50 / p99");
            for (String phase : List.of("몸풀기", "통계가 쉴 때", "몫을 안 정함", "초마다 2MB로 정함")) {
                boolean quiet = phase.equals("통계가 쉴 때");
                // #region quota
                var stats = new ClientQuotaEntity(Map.of(ClientQuotaEntity.USER, "stats"));
                var limit = new ClientQuotaAlteration.Op("producer_byte_rate", 2_000_000.0);
                if (phase.startsWith("초마다"))
                    boss.alterClientQuotas(List.of(
                            new ClientQuotaAlteration(stats, List.of(limit)))).all().get();
                // #endregion
                if (phase.startsWith("초마다")) Thread.sleep(12_000);          // 브로커는 최근 11초를 평균 내요. 앞의 것이 섞이지 않게 기다려요
                var stop = new AtomicBoolean(); var sent = new AtomicLong(); double[] throttled = {0}; long t0 = System.nanoTime();
                var pumps = new ArrayList<Thread>(); for (int k = 0; k < 4; k++) pumps.add(new Thread(() -> { try (var p = producer(Secure.as("stats", bulk, "batch.size", 64_000, "linger.ms", 5, "buffer.memory", 1_000_000, "client.id", "stats"))) {
                    String body = "x".repeat(1000); while (!stop.get()) p.send(new ProducerRecord<>(big, "k", body), (m, e) -> { if (e == null) sent.addAndGet(1000); });
                    for (var m : p.metrics().values()) if (m.metricName().name().equals("produce-throttle-time-avg")) throttled[0] = (double) m.metricValue();
                } }));
                if (!quiet) { pumps.forEach(Thread::start); Thread.sleep(phase.startsWith("초마다") ? 6000 : 1500); sent.set(0); t0 = System.nanoTime(); }
                var ms = new ArrayList<Double>();
                try (var p = producer(Secure.as("returns", pw, "linger.ms", 0))) { for (int i = 0; i < 800; i++) { long t = System.nanoTime(); send(p, topic, 0, "A:R1", "E" + i); ms.add((System.nanoTime() - t) / 1e6); Thread.sleep(8); } }
                double sec = (System.nanoTime() - t0) / 1e9, mb = sent.get() / 1e6 / sec; stop.set(true); if (!quiet) for (var t : pumps) t.join(); ms.sort(null);
                if (!phase.equals("몸풀기")) say("%s%s%s%.1fms / %.1fms", wide(phase, 24), wide(quiet ? "-" : "%.0fMB/초".formatted(mb), 18), wide(quiet ? "-" : "요청마다 %.0fms".formatted(throttled[0]), 24), ms.get(400), ms.get(792));
            }
        }
    }
}

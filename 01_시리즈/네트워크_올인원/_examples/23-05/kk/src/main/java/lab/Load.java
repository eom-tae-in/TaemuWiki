package lab;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;

/** Kafka에 보내는 쪽을 봐요. 서버는 kafka1, kafka2, kafka3이에요.
 *  kk Load pack               초마다 2,000건을 5초 동안 보내며 묶기와 압축을 견줘요
 *  kk Load acks               하나 보내고 답을 받는 데 걸린 시간
 *  kk Load safe 초 [설정=값]   10ms마다 번호를 보내고, 됐다고 들은 것이 나중에도 있는지 세요(토픽 safe, 조각 하나)
 *  kk Load full [설정=값]      Kafka가 답하지 않을 때 send()가 언제부터 멈추는지 */
class Load {
    static final String AT = "kafka1:9092,kafka2:9092,kafka3:9092";
    static long start = System.nanoTime(); static double now() { return (System.nanoTime() - start) / 1e9; }
    static void say(String f, Object... a) { System.out.printf("%5.1f초  %s%n", now(), String.format(f, a)); }
    static KafkaProducer<String, String> maker(String... more) { return new KafkaProducer<>(Meet.conf(AT, more)); }
    static double metric(Producer<?, ?> p, String name) { return p.metrics().entrySet().stream().filter(e -> e.getKey().name().equals(name) && e.getKey().group().equals("producer-metrics")).mapToDouble(e -> ((Number) e.getValue().metricValue()).doubleValue()).findFirst().orElse(-1); }
    static String rental(int i) { return "{\"rentalId\":%d,\"bikeId\":%d,\"user\":\"mina\",\"station\":\"서울역 3번 출구\",\"startedAt\":\"2026-12-24T09:%02d:%02dZ\",\"type\":\"RENTED\"}".formatted(100000 + i, i % 500, i / 60 % 60, i % 60); }

    public static void main(String[] a) throws Exception {
        String[] more = Arrays.copyOfRange(a, Math.min(a.length, a[0].equals("safe") ? 2 : 1), a.length);
        switch (a[0]) { case "pack" -> pack(); case "acks" -> acks(); case "safe" -> safe(Integer.parseInt(a[1]), more); case "full" -> full(more); }
        System.exit(0);
    }

    static void pack() throws Exception {
        System.out.println("설정                         요청 수  요청당 글   보낸 양  답까지");
        for (int round = 0; round < 2; round++) for (String[] c : new String[][]{{"linger.ms=0"}, {"linger.ms=5"}, {"linger.ms=50"}, {"linger.ms=50", "compression.type=lz4"}, {"linger.ms=50", "compression.type=zstd"}}) {
            try (var p = maker(c)) { p.partitionsFor("bikes"); var took = new DoubleAdder(); double r0 = metric(p, "request-total"), b0 = metric(p, "outgoing-byte-total"); int n = round == 0 ? 2000 : 10_000; long next = System.nanoTime();
                for (int i = 0; i < n; i++) { long t = System.nanoTime(); p.send(new ProducerRecord<>("bikes", "" + i % 500, rental(i)), (m, e) -> took.add((System.nanoTime() - t) / 1e6)); next += 500_000; long left = next - System.nanoTime(); if (left > 0) TimeUnit.NANOSECONDS.sleep(left); }
                p.flush(); if (round == 1) System.out.printf("%-28s %6.0f %8.1f %7.0fKB %5.1fms%n", String.join(" ", c).replace("compression.type=", ""), metric(p, "request-total") - r0, metric(p, "records-per-request-avg"), (metric(p, "outgoing-byte-total") - b0) / 1000, took.sum() / n); }
        }
    }

    static void acks() throws Exception {
        for (int round = 0; round < 2; round++) for (String how : new String[]{"0", "1", "all"}) try (var p = maker("acks=" + how, "enable.idempotence=false", "linger.ms=0")) {
            var t = new ArrayList<Double>(); for (int i = 0; i < 1000; i++) { long s = System.nanoTime(); p.send(new ProducerRecord<>("bikes", 0, null, rental(i))).get(); t.add((System.nanoTime() - s) / 1e6); }
            Collections.sort(t); if (round == 1) System.out.printf("acks=%-3s  가운데 %.1fms  느린 1%% %.1fms%n", how, t.get(500), t.get(990)); }
    }

    static void safe(int secs, String... more) throws Exception {
        var ok = ConcurrentHashMap.<Integer>newKeySet(); var bad = new ConcurrentHashMap<String, Integer>(); int i = 0; var last = new AtomicReference<>(0.0); var gap = new AtomicReference<>(0.0);
        try (var p = maker(more)) { p.partitionsFor("safe"); start = System.nanoTime();
            while (now() < secs) { int n = ++i; p.send(new ProducerRecord<>("safe", 0, null, "" + n), (m, e) -> { if (e == null) { ok.add(n); gap.updateAndGet(g -> Math.max(g, now() - last.get())); last.set(now()); } else bad.merge(e.getClass().getSimpleName(), 1, Integer::sum); }); Thread.sleep(10); } }
        System.out.printf("보낸 것 %,d, 됐다고 들은 것 %,d, 실패 %s, 답이 가장 오래 끊긴 시간 %.1f초%n", i, ok.size(), bad, gap.get());
        var there = read(); var lost = ok.stream().filter(n -> !there.containsKey(n)).sorted().toList(); long twice = there.values().stream().filter(c -> c > 1).count();
        System.out.printf("됐다고 했는데 없는 것 %,d%s, 두 번 있는 것 %,d%n", lost.size(), lost.isEmpty() ? "" : " (" + lost.getFirst() + "번부터 " + lost.getLast() + "번까지)", twice);
    }
    static Map<Integer, Integer> read() { var c = Meet.conf(AT, "key.deserializer=" + StringDeserializer.class.getName(), "value.deserializer=" + StringDeserializer.class.getName()); var m = new HashMap<Integer, Integer>();
        try (var in = new KafkaConsumer<String, String>(c)) { var tp = new org.apache.kafka.common.TopicPartition("safe", 0); in.assign(List.of(tp)); in.seekToBeginning(List.of(tp)); long end = in.endOffsets(List.of(tp)).get(tp);
            while (in.position(tp) < end) in.poll(Duration.ofMillis(200)).forEach(r -> m.merge(Integer.parseInt(r.value()), 1, Integer::sum)); } return m; }

    static void full(String... more) throws Exception {
        try (var p = maker(more)) { p.partitionsFor("bikes"); System.out.println("준비됨"); System.in.read(); start = System.nanoTime(); var big = "x".repeat(10_000); int n = 0; double worst = 0;
            while (now() < 20) { double t = now(); try { p.send(new ProducerRecord<>("bikes", 0, null, big)); n++; } catch (Exception e) { say("%d번째 send()가 실패: %s", n, e.getMessage()); break; } if (now() - t > 0.5 && worst == 0) { worst = now() - t; say("%d번째 send()가 %.1f초 멈췄어요", n, worst); } Thread.sleep(1); }
            p.close(Duration.ZERO); }
    }
}

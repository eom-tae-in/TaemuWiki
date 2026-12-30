package lab;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;

/** Kafka에서 읽는 쪽을 봐요. 토픽 rides(조각 6개)에 10ms마다 글이 하나씩 와요.
 *  kk Group join eager|coop|new [느린 ms]   읽는 앱 가, 나가 있는데 다가 들어와요. 조각마다 얼마나 멈추는지. 느린 ms를 주면 나는 한 번 읽을 때마다 그만큼 일해요
 *  kk Group read 이름 초 [설정=값]          혼자 읽으며 맡은 조각이 바뀌는 때와 멈춘 시간을 적어요
 *  kk Group write 초                         10ms마다 글을 하나씩 써요
 *  kk Group kick 초                          한 묶음에 12초 걸리는 앱과 옆의 앱. 정한 시간(max.poll.interval.ms) 6초
 *  kk Group wait                             읽을 것이 없을 때 보내는 요청 수와, 글이 온 뒤 받기까지의 시간 */
class Group {
    static final String T = "rides"; static long start = System.nanoTime(); static double now() { return (System.nanoTime() - start) / 1e9; }
    static synchronized void say(String f, Object... a) { System.out.printf("%5.1f초  %s%n", now(), String.format(f, a)); }
    static String nums(Collection<TopicPartition> ps) { return ps.stream().map(TopicPartition::partition).sorted().map(String::valueOf).collect(Collectors.joining(",")); }
    static Properties conf(String group, String how, String... more) {
        var p = Meet.conf(Load.AT, more); p.put("group.id", group); p.put("key.deserializer", StringDeserializer.class); p.put("value.deserializer", StringDeserializer.class); p.putIfAbsent("auto.offset.reset", "latest");
        if (how.equals("coop")) p.put("partition.assignment.strategy", CooperativeStickyAssignor.class.getName()); if (how.equals("new")) p.put("group.protocol", "consumer"); return p; }

    /** 읽는 앱 하나 */
    static class Reader extends Thread {
        final KafkaConsumer<String, String> in; final String who; final long slow; volatile boolean on = true; final Semaphore began = new Semaphore(0); volatile int has; final Set<Integer> fresh = new HashSet<>(); final Map<Integer, Double> last, gap; final Map<Integer, String> by; final boolean talk;
        Reader(String who, Properties p, long slow, Map<Integer, Double> last, Map<Integer, Double> gap, Map<Integer, String> by, boolean talk) { this.who = who; in = new KafkaConsumer<>(p); this.slow = slow; this.last = last; this.gap = gap; this.by = by; this.talk = talk; }
        public void run() {
            in.subscribe(List.of(T), new ConsumerRebalanceListener() {
                public void onPartitionsRevoked(Collection<TopicPartition> ps) { if (talk && !ps.isEmpty()) say("%s: %s번을 내려놓음", who, nums(ps)); has -= ps.size(); }
                public void onPartitionsAssigned(Collection<TopicPartition> ps) { has += ps.size(); ps.forEach(p -> fresh.add(p.partition())); if (talk && !ps.isEmpty()) say("%s: %s번을 맡음", who, nums(ps)); }
                public void onPartitionsLost(Collection<TopicPartition> ps) { if (talk && !ps.isEmpty()) say("%s: %s번을 빼앗김", who, nums(ps)); } });
            while (on) { var rs = in.poll(Duration.ofMillis(100)); double t = now(); var old = new TreeSet<Integer>(); long age = 0;
                for (var r : rs) { int p = r.partition(); var before = last.put(p, t); if (before != null) gap.merge(p, t - before, Math::max); by.put(p, who);
                    if (fresh.remove(p) && t > 5 && System.currentTimeMillis() - r.timestamp() > 1000) { old.add(p); age = Math.max(age, (System.currentTimeMillis() - r.timestamp()) / 1000); } }
                if (talk && !old.isEmpty()) say("%s: %s번에서 받은 첫 글은 %d초 전의 것", who, old.stream().map(String::valueOf).collect(Collectors.joining(",")), age);
                if (slow > 0 && !rs.isEmpty()) try { began.release(); Thread.sleep(slow); } catch (InterruptedException e) { } }
            in.close();
        }
    }
    static Thread writer(double secs) { return Thread.startVirtualThread(() -> { try (var p = Load.maker("linger.ms=0")) { for (int i = 0; now() < secs; i++) { p.send(new ProducerRecord<>(T, i % 6, null, "" + i)); Thread.sleep(10); } } catch (InterruptedException e) { } }); }

    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "join" -> join(a[1], a.length > 2 ? Long.parseLong(a[2]) : 0);
            case "read" -> { var gap = new ConcurrentHashMap<Integer, Double>(); var by = new ConcurrentHashMap<Integer, String>(); var r = new Reader(a[1], conf("solo", "", Arrays.copyOfRange(a, 3, a.length)), 0, new ConcurrentHashMap<>(), gap, by, true); start = System.nanoTime(); r.start();
                Thread.sleep(Long.parseLong(a[2]) * 1000); r.on = false; r.join(); System.out.println(a[1] + ": 조각마다 가장 오래 멈춘 시간 " + show(gap)); }
            case "write" -> { start = System.nanoTime(); writer(Double.parseDouble(a[1])).join(); }
            case "kick" -> kick(Double.parseDouble(a[1]));
            case "wait" -> idle();
        }
        System.exit(0);
    }
    static String show(Map<Integer, Double> gap) { return new TreeMap<>(gap).entrySet().stream().map(e -> "%d번 %.1f초".formatted(e.getKey(), e.getValue())).collect(Collectors.joining("  ")); }

    static void join(String how, long slow) throws Exception {
        var last = new ConcurrentHashMap<Integer, Double>(); var gap = new ConcurrentHashMap<Integer, Double>(); var by = new ConcurrentHashMap<Integer, String>(); String g = "g-" + System.nanoTime();
        var out = writer(90); var A = new Reader("가", conf(g, how), 0, last, gap, by, true); var B = new Reader("나", conf(g, how), slow, last, gap, by, true); A.start(); Thread.sleep(1500); B.start();
        while (A.has != 3 || B.has != 3 || by.size() < 6) Thread.sleep(200); Thread.sleep(6000);
        if (slow > 0) { B.began.drainPermits(); B.began.acquire(); }                  // 나가 일을 막 시작한 때에 맞춰요
        System.out.println("---- 다가 들어와요"); gap.clear(); start = System.nanoTime(); var was = new TreeMap<>(by); var C = new Reader("다", conf(g, how), 0, last, gap, by, true); last.replaceAll((k, v) -> 0.0); C.start(); Thread.sleep(20_000);
        System.out.println("조각마다 가장 오래 멈춘 시간"); for (var e : was.entrySet()) System.out.printf("  %d번  %s%s  %.1f초%n", e.getKey(), e.getValue(), by.get(e.getKey()).equals(e.getValue()) ? "가 계속" : "에서 " + by.get(e.getKey()) + "로", gap.getOrDefault(e.getKey(), -1.0));
    }

    static void kick(double secs) throws Exception {
        String g = "k-" + System.nanoTime(); var seen = new ConcurrentHashMap<String, Set<String>>(); start = System.nanoTime();
        try (var p = Load.maker()) { for (int i = 0; i < 6; i++) p.send(new ProducerRecord<>("jobs", i % 2, null, "일" + i)).get(); }
        for (String who : new String[]{"느린 앱", "옆의 앱"}) new Thread(() -> { var c = conf(g, "", "auto.offset.reset=earliest", "max.poll.interval.ms=6000", "session.timeout.ms=6000", "heartbeat.interval.ms=1000", "enable.auto.commit=false");
            try (var in = new KafkaConsumer<String, String>(c)) { in.subscribe(List.of("jobs")); while (now() < secs) { var rs = in.poll(Duration.ofMillis(200)); if (rs.isEmpty()) continue;
                for (var r : rs) { seen.computeIfAbsent(r.value(), k -> ConcurrentHashMap.newKeySet()).add(who); say("%s: %s 시작", who, r.value()); if (who.startsWith("느린")) Thread.sleep(4000); }
                try { in.commitSync(); say("%s: 여기까지 했다고 적음", who); } catch (CommitFailedException e) { say("%s: 적지 못함. %s", who, e.getClass().getSimpleName()); } } } catch (InterruptedException e) { } }).start();
        Thread.sleep((long) (secs * 1000) + 500); System.out.println("두 앱이 모두 한 일: " + seen.entrySet().stream().filter(e -> e.getValue().size() > 1).map(Map.Entry::getKey).sorted().toList());
    }

    static void idle() throws Exception {
        for (String min : new String[]{"1", "100000"}) { var c = conf("w-" + System.nanoTime(), "", "fetch.min.bytes=" + min); try (var in = new KafkaConsumer<String, String>(c); var out = Load.maker("linger.ms=0")) {
            in.assign(IntStream.range(0, 6).mapToObj(i -> new TopicPartition(T, i)).toList()); in.seekToEnd(in.assignment()); long end = System.nanoTime() + 2_000_000_000L; while (System.nanoTime() < end) in.poll(Duration.ofMillis(100));
            double f0 = fetches(in); long t0 = System.nanoTime(); while (System.nanoTime() - t0 < 5_000_000_000L) in.poll(Duration.ofMillis(100)); double per = (fetches(in) - f0) / 5;
            double sum = 0; for (int i = 0; i < 20; i++) { long t = System.nanoTime(); out.send(new ProducerRecord<>(T, 0, null, "x")); while (in.poll(Duration.ofMillis(1000)).isEmpty()) { } sum += (System.nanoTime() - t) / 1e6; Thread.sleep(37); }
            System.out.printf("fetch.min.bytes=%-6s  쉬는 동안 초마다 요청 %.1f개  글이 온 뒤 받기까지 평균 %.0fms%n", min, per, sum / 20); } }
    }
    static double fetches(Consumer<?, ?> c) { return c.metrics().entrySet().stream().filter(e -> e.getKey().name().equals("fetch-total") && e.getKey().tags().size() == 1).mapToDouble(e -> ((Number) e.getValue().metricValue()).doubleValue()).max().orElse(0); }
}

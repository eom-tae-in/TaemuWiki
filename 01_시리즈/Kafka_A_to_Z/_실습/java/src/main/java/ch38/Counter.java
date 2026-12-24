package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.processor.StateRestoreListener;

/** 손님마다 반납 횟수를 세는 앱. 따로 떨어진 프로세스로 켜서 진짜로 죽여 봐요. */
public class Counter {
    // #region topology
    static Topology topology(String topic) {
        var b = new StreamsBuilder();
        b.<String, String>stream(topic)
         .groupByKey()
         .count(Materialized.as("by-rider"));
        return b.build();
    }
    // #endregion

    // #region listener
    /** 되살린 줄의 수를 세요. 실서비스에서는 이 수와 시간을 지표로 내보내요. */
    static class Restored implements StateRestoreListener {
        final AtomicLong rows = new AtomicLong();
        public void onRestoreStart(TopicPartition p, String store,
                                   long from, long to) {}
        public void onBatchRestored(TopicPartition p, String store,
                                    long at, long n) { rows.addAndGet(n); }
        public void onRestoreEnd(TopicPartition p, String store, long total) {}
    }
    // #endregion

    /** 인자: 토픽, 앱 이름, 저장할 폴더, 설정=값 … */
    public static void main(String[] a) throws Exception {
        long began = System.nanoTime(); var more = new ArrayList<Object>(List.of("state.dir", a[2]));
        for (int i = 3; i < a.length; i++) { more.add(a[i].split("=")[0]); more.add(a[i].split("=")[1]); }
        var s = new KafkaStreams(topology(a[0]), settings(a[1], more.toArray())); var restored = new Restored(); s.setGlobalStateRestoreListener(restored);
        s.setStateListener((now, before) -> System.out.printf("%s %d %d%n", now, restored.rows.get(), (System.nanoTime() - began) / 1_000_000));
        s.start();
        var in = new BufferedReader(new InputStreamReader(System.in));
        for (String line; (line = in.readLine()) != null && !line.equals("quit"); )       // 부모가 묻는 말에 답해요
            if (line.startsWith("get ")) System.out.println("ANSWER " + ask(s, line.substring(4)));
            else if (line.equals("tasks")) System.out.println("TASKS " + s.metadataForLocalThreads().stream().mapToInt(m -> m.activeTasks().size()).sum() + " " + s.metadataForLocalThreads().stream().mapToInt(m -> m.standbyTasks().size()).sum());
        s.close(); System.out.println("CLOSED 0 0"); System.exit(0);
    }
    static String ask(KafkaStreams s, String key) { try { return "" + store(s, "by-rider").get(key); } catch (Exception e) { return e.getClass().getSimpleName(); } }

    /** 부모 쪽에서 들고 있는 손잡이 */
    static final class Node implements AutoCloseable {
        final Process process; final PrintWriter to; final BlockingQueue<String> lines = new LinkedBlockingQueue<>(); final String dir;
        Node(String topic, String app, String dir, String... settings) throws Exception {
            var all = new ArrayList<>(List.of(topic, app, dir)); all.addAll(List.of(settings)); this.dir = dir;
            process = spawn(Counter.class, all.toArray(String[]::new)); to = new PrintWriter(process.getOutputStream(), true);
            Thread.ofVirtual().start(() -> { try (var r = process.inputReader()) { r.lines().forEach(lines::add); } catch (Exception gone) { } });
        }
        /** 그 말로 시작하는 줄이 올 때까지 기다려요. */
        String[] until(String word, int seconds) throws Exception {
            for (long end = System.nanoTime() + seconds * 1_000_000_000L; ; ) { String l = lines.poll(Math.max(1, end - System.nanoTime()), TimeUnit.NANOSECONDS); if (l == null) throw new IllegalStateException(word + "를 못 받았어요"); if (l.startsWith(word)) return l.split(" "); }
        }
        String ask(String key) throws Exception { lines.removeIf(l -> l.startsWith("ANSWER")); to.println("get " + key); return until("ANSWER", 20)[1]; }
        int[] tasks() throws Exception { to.println("tasks"); var t = until("TASKS", 20); return new int[] {Integer.parseInt(t[1]), Integer.parseInt(t[2])}; }
        void quit() throws Exception { to.println("quit"); process.waitFor(30, TimeUnit.SECONDS); }
        void kill() throws Exception { process.destroyForcibly().waitFor(); }
        @Override public void close() { process.destroyForcibly(); }
    }
    /** 죽은 앱이 그룹에서 빠질 때까지 기다려요. 이 시간은 따로 재요. */
    static double empty(String app) throws Exception {
        long t = System.nanoTime();
        try (var admin = admin()) { await(60, "그룹이 비기", () -> {
            try { return admin.describeConsumerGroups(List.of(app)).all().get().get(app).members().isEmpty(); }
            catch (ExecutionException e) { if (e.getCause() instanceof org.apache.kafka.common.errors.GroupIdNotFoundException) return true; throw e; }   // 저장한 위치도 없으면 그룹째 사라져요
        }); }
        return (System.nanoTime() - t) / 1e9;
    }
    static String dir(String name) { return Objects.requireNonNullElse(System.getenv("RUN"), "/tmp") + "/streams/" + name; }
    static void wipeDir(String dir) throws Exception { try (var all = java.nio.file.Files.walk(java.nio.file.Path.of(dir))) { for (var p : all.sorted(Comparator.reverseOrder()).toList()) java.nio.file.Files.delete(p); } }

    /** 손님 riders명의 반납 n건을 빠르게 넣어요. */
    static void fill(String topic, int n, int riders) throws Exception {
        try (var p = producer("linger.ms", 20, "batch.size", 200_000, "compression.type", "lz4")) { for (int i = 0; i < n; i++) p.send(new org.apache.kafka.clients.producer.ProducerRecord<>(topic, "U" + i % riders, "E" + i)); p.flush(); }
    }
}

package ch19;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** poll은 한 스레드만, 일은 여러 스레드가 해요. 같은 키는 늘 같은 줄(lane)로 보내서 키 안의 순서를 지켜요. */
public class Workers implements AutoCloseable {
    public interface Work { void on(ConsumerRecord<String, String> r) throws Exception; }
    record Done(Tracker list, long offset) {}

    private final KafkaConsumer<String, String> consumer;
    private final List<ThreadPoolExecutor> lanes = new ArrayList<>();
    private final Queue<Done> finished = new ConcurrentLinkedQueue<>();          // 일꾼이 poll 스레드에 건네는 완료 쪽지
    private final Map<TopicPartition, Tracker> trackers = new HashMap<>();       // poll 스레드만 만져요
    private final Map<TopicPartition, Long> sent = new HashMap<>();              // 저장하겠다고 보낸 위치
    private final int limit; private final boolean byKey; private final Work work; private final long drainMs;
    private final Thread poller; private volatile boolean stop;
    public volatile int most; public volatile Exception failed;

    public Workers(String topic, String group, int workers, int limit, boolean byKey, long drainMs, Work work) {
        this.limit = limit; this.byKey = byKey; this.work = work; this.drainMs = drainMs;
        if (byKey) for (int i = 0; i < workers; i++) lanes.add(pool(1)); else lanes.add(pool(workers));
        consumer = consumer(group, "max.poll.records", 50, "partition.assignment.strategy", CooperativeStickyAssignor.class.getName());
        poller = new Thread(() -> run(topic)); poller.start();
    }
    private static ThreadPoolExecutor pool(int n) { return (ThreadPoolExecutor) Executors.newFixedThreadPool(n, r -> { var t = new Thread(r); t.setDaemon(true); return t; }); }

    // #region loop
    private void loop() {
        while (!stop) {
            for (var r : consumer.poll(Duration.ofMillis(50))) {
                var tp = new TopicPartition(r.topic(), r.partition());
                var list = trackers.computeIfAbsent(tp, x -> new Tracker());
                list.received(r.offset());
                laneOf(r.key()).execute(() -> handle(list, r));    // 일은 넘기고
            }
            collect();                                             // 끝난 것을 모으고
            int open = trackers.values().stream().mapToInt(Tracker::open).sum();
            if (open >= limit) consumer.pause(consumer.assignment());
            else consumer.resume(consumer.paused());
            most = Math.max(most, open);
        }
    }

    private void collect() {
        for (Done d; (d = finished.poll()) != null; ) d.list().finished(d.offset());
        var next = new HashMap<TopicPartition, OffsetAndMetadata>();
        trackers.forEach((tp, list) -> {
            if (sent.getOrDefault(tp, -1L) != list.next())
                next.put(tp, new OffsetAndMetadata(list.next()));
        });
        if (next.isEmpty()) return;
        next.forEach((tp, o) -> sent.put(tp, o.offset()));
        consumer.commitAsync(next, (o, error) -> {                 // 실패하면 다음 바퀴에 그때의 위치로
            if (error != null) sent.keySet().removeAll(o.keySet());
        });
    }
    // #endregion

    private ExecutorService laneOf(String key) { return lanes.get(byKey ? Math.floorMod(key.hashCode(), lanes.size()) : 0); }

    private void handle(Tracker list, ConsumerRecord<String, String> r) {
        try { work.on(r); finished.add(new Done(list, r.offset())); } catch (Exception e) { failed = e; }   // 실패하면 완료 쪽지를 안 줘요. 그 자리에서 커밋이 멈춰요
    }

    // #region revoke
    private void letGo(Collection<TopicPartition> parts) {
        long until = System.nanoTime() + drainMs * 1_000_000;
        var mine = new HashMap<>(trackers); mine.keySet().retainAll(parts);
        while (mine.values().stream().anyMatch(list -> list.open() > 0)
                && System.nanoTime() < until) {
            collect(); sleep(5);                                   // 정한 시간까지만 기다려요
        }
        var last = new HashMap<TopicPartition, OffsetAndMetadata>();
        mine.forEach((p, list) -> last.put(p, new OffsetAndMetadata(list.next())));
        if (!last.isEmpty()) consumer.commitSync(last);            // 이어서 끝난 데까지
        forget(parts);                                             // 늦은 완료는 버려진 목록으로 가요
    }
    // #endregion
    private void forget(Collection<TopicPartition> parts) { trackers.keySet().removeAll(parts); sent.keySet().removeAll(parts); }

    private void run(String topic) {
        try {
            consumer.subscribe(List.of(topic), new ConsumerRebalanceListener() {
                public void onPartitionsRevoked(Collection<TopicPartition> p) { letGo(p); }
                public void onPartitionsLost(Collection<TopicPartition> p) { forget(p); }
                public void onPartitionsAssigned(Collection<TopicPartition> p) { }
            });
            loop();
            consumer.close();                                      // onPartitionsRevoked가 불려요
        } catch (Exception e) { failed = e; }
    }
    private static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
    @Override public void close() throws Exception { stop = true; poller.join(30_000); lanes.forEach(ExecutorService::shutdownNow); if (failed != null) throw failed; }
}

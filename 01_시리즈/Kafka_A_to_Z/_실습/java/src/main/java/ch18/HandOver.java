package ch18;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.RebalanceInProgressException;

/** 파티션을 내려놓기 직전에 끝낸 위치를 저장하는 것과 안 하는 것을 견줘요. 평소에는 5초에 한 번만 저장해요. */
public class HandOver {
    public static void main(String[] args) throws Exception { run(false); run(true); }

    static void run(boolean polite) throws Exception {
        String topic = topic("hand-over", 2), group = group("hand-over");
        var times = new ConcurrentHashMap<String, Integer>();
        // 묶음을 작게 해서 두 파티션을 번갈아 받아요. 크면 한 파티션을 다 비운 뒤 다른 파티션을 읽어요
        try (var p = producer("linger.ms", 5, "batch.size", 1000)) {
            for (int i = 0; i < 3000; i++) p.send(new org.apache.kafka.clients.producer.ProducerRecord<>(topic, i % 2, "A:R" + i, "E" + i));
            p.flush();
            var one = new Worker(topic, group, polite, times); one.start(); Thread.sleep(1000);
            var two = new Worker(topic, group, polite, times); two.start();
            await(40, "모두 처리", () -> times.size() == 3000);
            Thread.sleep(300); one.stop = two.stop = true; one.join(); two.join();
        }
        say("%s → 반납 3,000건, 두 번 처리한 것 %d건", polite ? "내려놓기 직전에 저장" : "그냥 내려놓기", times.values().stream().filter(n -> n > 1).count());
    }

    static class Worker extends Thread {
        final String topic, group; final boolean polite; final Map<String, Integer> times; volatile boolean stop;
        final Map<TopicPartition, OffsetAndMetadata> done = new HashMap<>();      // 끝냈지만 아직 저장하지 않은 위치
        Worker(String topic, String group, boolean polite, Map<String, Integer> times) { this.topic = topic; this.group = group; this.polite = polite; this.times = times; }

        @Override public void run() {
            try (var c = consumer(group, "max.poll.records", 20, "heartbeat.interval.ms", 500, "max.partition.fetch.bytes", 1000, "partition.assignment.strategy", CooperativeStickyAssignor.class.getName())) {
                // #region listener
                c.subscribe(List.of(topic), new ConsumerRebalanceListener() {
                    public void onPartitionsRevoked(Collection<TopicPartition> parts) {
                        if (polite) c.commitSync(done);   // 아직 내 것이에요. 끝낸 데까지 저장해요
                        done.keySet().removeAll(parts);
                    }
                    public void onPartitionsLost(Collection<TopicPartition> parts) {
                        done.keySet().removeAll(parts);   // 이미 남의 것이에요. 저장하지 않아요
                    }
                    public void onPartitionsAssigned(Collection<TopicPartition> parts) { }
                });
                // #endregion
                long last = System.nanoTime();
                while (!stop) {
                    for (var r : c.poll(Duration.ofMillis(100))) {
                        Thread.sleep(2); times.merge(r.value(), 1, Integer::sum);
                        done.put(new TopicPartition(r.topic(), r.partition()), new OffsetAndMetadata(r.offset() + 1));
                    }
                    if (System.nanoTime() - last > 5_000_000_000L) {
                        // #region during
                        try { c.commitSync(done); last = System.nanoTime(); }
                        catch (RebalanceInProgressException e) {
                            // 재할당 중이에요. poll을 더 부른 뒤 다시 저장해요
                        }
                        // #endregion
                    }
                }
                c.commitSync(done);
            } catch (InterruptedException e) { throw new IllegalStateException(e); }
        }
    }
}

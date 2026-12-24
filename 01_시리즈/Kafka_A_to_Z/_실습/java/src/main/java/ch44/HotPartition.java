package ch44;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import lab.Watch;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 같은 양이 들어와도, 큰 지역 하나에 몰리면 그 파티션만 밀려요. 합계와 평균은 이것을 숨겨요. */
public class HotPartition {
    static final int PARTITIONS = 6, RATE = 300, SECONDS = 15;

    public static void main(String[] args) throws Exception {
        for (boolean hot : new boolean[] {false, true}) {
            String topic = topic("hot", PARTITIONS), group = group("rewards"); var stop = new AtomicBoolean();
            var sent = new AtomicIntegerArray(PARTITIONS); var worked = new AtomicIntegerArray(PARTITIONS); var busy = new AtomicLongArray(PARTITIONS); var threads = new ArrayList<Thread>();
            for (int m = 0; m < PARTITIONS; m++) {
                int mine = m;
                var t = new Thread(() -> {
                    try (var c = consumer(group, "max.poll.records", 20)) {
                        var tp = new TopicPartition(topic, mine); c.assign(List.of(tp)); c.commitSync(Map.of(tp, new OffsetAndMetadata(0))); c.seek(tp, 0);
                        while (!stop.get()) {
                            var batch = c.poll(Duration.ofMillis(100)); long from = System.nanoTime();
                            for (var r : batch) { Thread.sleep(9); worked.incrementAndGet(mine); }           // 한 건에 9ms쯤 걸리는 지급
                            if (!batch.isEmpty()) c.commitSync();
                            busy.addAndGet(mine, System.nanoTime() - from);
                        }
                    } catch (Exception e) { e.printStackTrace(); }
                });
                t.start(); threads.add(t);
            }
            Thread.sleep(1000);
            try (var p = producer("linger.ms", 0); var watch = new Watch()) {
                long start = System.nanoTime(), next = start; for (int i = 0; i < PARTITIONS; i++) busy.set(i, 0);
                for (int n = 0; n < RATE * SECONDS; n++) {
                    // #region pick
                    // 집중: 열 건 가운데 여섯 건이 가장 큰 지역(2번 파티션)의 반납이에요
                    int partition = hot && n % 10 < 6 ? 2 : n % PARTITIONS;
                    // #endregion
                    p.send(new ProducerRecord<>(topic, partition, "A:R" + n, "E" + n)); sent.incrementAndGet(partition);
                    if (n % 30 == 29) { next += 100_000_000L; Thread.sleep(Math.max(0, (next - System.nanoTime()) / 1_000_000)); }
                }
                p.flush(); var rows = watch.look(group, topic); double all = (System.nanoTime() - start) / 1e9;
                long lag = rows.stream().mapToLong(Watch.Row::lag).sum();
                say("[%s] 유입 %d건/초, %d초 뒤", hot ? "한 지역에 집중" : "균등", RATE, SECONDS);
                say("  %s%s%s%s%s", wide("파티션", 9), wide("유입/초", 10), wide("밀린 양", 10), wide("가장 오래된 것", 17), "바쁜 시간");
                for (var r : rows) say("  %s%s%s%s%.0f%%", wide(r.partition() + "번", 9), wide("%.0f".formatted(sent.get(r.partition()) / all), 10), wide("%,d".formatted(r.lag()), 10), wide("%.1f초".formatted(r.age() / 1000.0), 17), Math.min(100, busy.get(r.partition()) / 1e7 / all));
                say("  → 파티션 평균 %,d건, 가장 밀린 파티션 %,d건, 소비자의 평균 바쁜 시간 %.0f%%%n", lag / PARTITIONS, rows.stream().mapToLong(Watch.Row::lag).max().getAsLong(), java.util.stream.IntStream.range(0, PARTITIONS).mapToDouble(i -> Math.min(100, busy.get(i) / 1e7 / all)).average().getAsDouble());
            }
            stop.set(true); for (var t : threads) t.join();
        }
    }
}

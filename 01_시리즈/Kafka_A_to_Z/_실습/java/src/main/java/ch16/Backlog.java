package ch16;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** poll은 빠르고 일은 느릴 때. 받은 것을 큐에 그냥 쌓는 것과, 가득 차면 pause로 멈추는 것을 견줘요. */
public class Backlog {
    static final int ALL = 20_000;

    public static void main(String[] args) throws Exception {
        String topic = topic("backlog", 1);
        String body = "x".repeat(1000);
        try (var p = producer("linger.ms", 20)) { for (int i = 0; i < ALL; i++) p.send(new ProducerRecord<>(topic, "A:R" + i, body)); }
        run(topic, false); run(topic, true);
    }

    static void run(String topic, boolean limited) throws Exception {
        var tp = new TopicPartition(topic, 0);
        var queue = new LinkedBlockingQueue<ConsumerRecord<String, String>>();
        var done = new java.util.concurrent.atomic.AtomicInteger();
        var worker = new Thread(() -> { try { while (true) { queue.take(); Thread.sleep(0, 200_000); done.incrementAndGet(); } } catch (InterruptedException stop) { } });
        worker.setDaemon(true); worker.start();
        int most = 0, pauses = 0;
        try (var c = consumer(group("backlog"))) {
            c.assign(List.of(tp));
            long until = System.nanoTime() + 3_000_000_000L;
            while (System.nanoTime() < until) {
                // #region pause
                for (var r : c.poll(Duration.ofMillis(100))) queue.add(r);
                if (limited && queue.size() > 1000 && c.paused().isEmpty()) {
                    c.pause(c.assignment());                  // 그만 주세요. poll은 계속 불러요
                    pauses++;
                }
                if (queue.size() < 500) c.resume(c.paused()); // 다시 주세요
                // #endregion
                most = Math.max(most, queue.size());
            }
            say("%s → 3초 뒤 position %,d, 끝낸 것 %,d%n  큐에 쌓인 가장 많은 건수 %,d%s", limited ? "1,000건이 넘으면 pause" : "그냥 쌓기", c.position(tp), done.get(), most, limited ? ", 멈춘 횟수 " + pauses : "");
        }
        worker.interrupt();
    }
}

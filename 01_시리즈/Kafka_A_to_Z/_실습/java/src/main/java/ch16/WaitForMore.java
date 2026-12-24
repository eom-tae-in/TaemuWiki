package ch16;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 브로커가 답을 모아서 줄지, 한 건이라도 있으면 바로 줄지. 1초에 20건이 오는 토픽에서 재요. */
public class WaitForMore {
    public static void main(String[] args) throws Exception {
        // 처음 한 번은 준비 운동이라 버려요
        run(1, 500, false);
        run(1, 500, true); run(100_000, 500, true); run(100_000, 100, true);
    }

    static void run(int min, int wait, boolean show) throws Exception {
        String topic = topic("wait", 1);
        var late = new ArrayList<Long>();
        try (var c = consumer(null, "fetch.min.bytes", min, "fetch.max.wait.ms", wait); var p = producer("linger.ms", 0)) {
            c.assign(List.of(new TopicPartition(topic, 0))); during(c, 300);
            long before = PollSizes.trips(c);
            var sender = new Thread(() -> { try { for (int i = 0; i < 60; i++) { p.send(new ProducerRecord<>(topic, "k", Long.toString(System.nanoTime()))); Thread.sleep(50); } } catch (InterruptedException e) { } });
            sender.start();
            while (late.size() < 60) for (var r : c.poll(java.time.Duration.ofMillis(1000))) late.add((System.nanoTime() - Long.parseLong(r.value())) / 1_000_000);
            Collections.sort(late);
            if (show) say("fetch.min.bytes %,7d, fetch.max.wait.ms %d → 60건에 다녀온 횟수 %2d, 도착까지 가운뎃값 %dms, 가장 늦은 것 %dms",
                    min, wait, PollSizes.trips(c) - before, late.get(30), late.get(59));
        }
    }
}

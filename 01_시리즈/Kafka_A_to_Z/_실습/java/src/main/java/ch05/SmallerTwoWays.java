package ch05;

import static lab.Lab.*;

import org.apache.kafka.clients.producer.ProducerRecord;

/** 자전거 10대의 상태 1,000건을 세 가지로 저장해요. 압축은 바이트를, 로그 정리는 줄을 줄여요. */
public class SmallerTwoWays {
    public static void main(String[] args) throws Exception {
        store("그대로", "none");
        store("압축(gzip)", "gzip");
        store("로그 정리(compact)", "none", "cleanup.policy=compact", "segment.ms=500", "min.cleanable.dirty.ratio=0.01");
    }

    static void store(String name, String compression, String... settings) throws Exception {
        String topic = topic("smaller", 1, settings);
        try (var p = producer("compression.type", compression, "linger.ms", 20)) {
            for (int i = 0; i < 1000; i++)
                p.send(new ProducerRecord<>(topic, 0, "A:B" + i % 10, "{\"tenantId\":\"A\",\"bikeId\":\"B" + i % 10 + "\",\"version\":" + i + ",\"status\":\"AVAILABLE\"}"));
            p.flush();
            if (settings.length > 0) {                         // 지금 쓰는 파일은 정리하지 않으니, 새 파일로 넘겨요
                Thread.sleep(700);
                send(p, topic, 0, "roll", "새 세그먼트를 여는 줄");
                await(40, "로그 정리", () -> all(topic).size() <= 11);
            }
        }
        say("%s → 읽히는 줄 %,d, 디스크 %,d바이트", name, all(topic).size(), size(topic, 0));
    }
}

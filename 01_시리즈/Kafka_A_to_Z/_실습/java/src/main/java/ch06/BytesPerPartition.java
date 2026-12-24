package ch06;

import static lab.Lab.*;

import org.apache.kafka.clients.producer.ProducerRecord;

/** retention.bytes는 토픽이 아니라 파티션마다의 한도예요. */
public class BytesPerPartition {
    public static void main(String[] args) throws Exception {
        String topic = topic("bytes", 3, "retention.bytes=2097152", "segment.bytes=1048576");
        String tenKb = "x".repeat(10_240);
        try (var p = producer()) {
            for (int i = 0; i < 1_800; i++) p.send(new ProducerRecord<>(topic, i % 3, "k", tenKb));   // 파티션마다 약 6MB
            p.flush();
        }
        await(20, "크기 정리", () -> size(topic, 0) < 3_200_000 && size(topic, 1) < 3_200_000 && size(topic, 2) < 3_200_000);
        double sum = 0;
        for (int i = 0; i < 3; i++) {
            double mb = size(topic, i) / 1048576.0; sum += mb;
            say("파티션 %d  %.1fMB  남은 번호 %d에서 %d까지", i, mb, start(topic, i), end(topic, i) - 1);
        }
        say("토픽 전체  %.1fMB (한도로 적은 값은 2MB)", sum);
    }
}

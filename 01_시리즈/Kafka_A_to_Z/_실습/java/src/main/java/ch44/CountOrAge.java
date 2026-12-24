package ch44;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.Watch;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 밀린 건수로 줄을 세우면 가장 급한 것이 맨 뒤로 가요. 기다린 시간과 지워지기까지 남은 시간을 함께 봐요. */
public class CountOrAge {
    static final long MIN = 60_000, KEEP = 24 * 60 * MIN;           // 토픽의 보관 기간은 하루예요

    static String span(long ms) {
        long m = Math.round(ms / (double) MIN);
        return m >= 120 ? "%d시간 %02d분".formatted(m / 60, m % 60) : ms >= MIN ? m + "분" : ms / 1000 + "초";
    }

    public static void main(String[] args) throws Exception {
        // 그룹 이름, 밀린 건수, 가장 오래된 것의 나이
        Object[][] cases = {{"통계", 9000, MIN / 2}, {"보상", 3, 40 * MIN}, {"지도", 500, KEEP - 25 * MIN}, {"알림", 0, 0L}};
        say("%s%s%s%s", wide("그룹", 8), wide("밀린 건수", 12), wide("가장 오래된 것", 17), "지워지기까지");
        try (var p = producer(); var admin = admin(); var watch = new Watch()) {
            for (var c : cases) {
                String topic = topic("age", 1, "retention.ms=" + KEEP), group = group("age"); int left = (int) c[1]; long now = System.currentTimeMillis(), oldest = (long) c[2];
                for (int i = 0; i < 100; i++) p.send(new ProducerRecord<>(topic, 0, now - oldest, "A:R" + i, "끝낸 일"));
                for (int i = 0; i < left; i++) p.send(new ProducerRecord<>(topic, 0, now - oldest + oldest * i / left, "A:R" + i, "남은 일"));
                p.flush();
                admin.alterConsumerGroupOffsets(group, Map.of(new TopicPartition(topic, 0), new OffsetAndMetadata(100))).all().get(10, TimeUnit.SECONDS);
                var row = watch.look(group, topic).get(0);
                // #region left
                long runway = KEEP - row.age();          // 보관 기간 - 가장 오래된 것의 나이
                // #endregion
                say("%s%s%s%s", wide(c[0], 8), wide("%,d".formatted(row.lag()), 12), wide(row.lag() == 0 ? "없음" : span(row.age()), 17), row.lag() == 0 ? "-" : span(runway));
            }
        }
    }
}

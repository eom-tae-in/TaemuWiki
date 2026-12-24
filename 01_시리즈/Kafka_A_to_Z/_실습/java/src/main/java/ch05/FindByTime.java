package ch05;

import static lab.Lab.*;

import java.time.*;
import java.util.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 시각으로 자리를 찾아요. 시각은 뒤섞여 들어올 수 있어요. */
public class FindByTime {
    public static void main(String[] args) throws Exception {
        String topic = topic("by-time", 1);
        var tp = new TopicPartition(topic, 0);
        var day = LocalDate.now(ZoneId.of("Asia/Seoul"));
        try (var p = producer()) {
            for (String at : List.of("10:00", "10:01", "10:05", "10:02", "10:06"))      // 10:02는 늦게 도착했어요
                say("오프셋 %d  timestamp %s", p.send(new ProducerRecord<>(topic, 0, millis(day, at), "k", at)).get().offset(), at);
        }
        try (var c = consumer(null)) {
            // #region find
            var found = c.offsetsForTimes(Map.of(tp, millis(day, "10:02")));
            // #endregion
            say("10:02부터 읽으려면 → 오프셋 %d", found.get(tp).offset());
            say("10:30부터 읽으려면 → %s", c.offsetsForTimes(Map.of(tp, millis(day, "10:30"))).get(tp));
        }
    }

    static long millis(LocalDate day, String time) {      // 아직 오지 않은 시각이 되지 않도록 어제 날짜로
        return day.minusDays(1).atTime(LocalTime.parse(time)).atZone(ZoneId.of("Asia/Seoul")).toInstant().toEpochMilli();
    }
}

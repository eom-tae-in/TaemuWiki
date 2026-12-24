package ch06;

import static lab.Lab.*;

import java.time.*;
import java.util.concurrent.ExecutionException;
import org.apache.kafka.clients.producer.*;

/** 보존은 레코드의 timestamp로 재요. 보낸 때가 아니에요. */
public class OldTimestamp {
    public static void main(String[] args) throws Exception {
        String week = topic("old-time", 1, "retention.ms=604800000"), second = topic("future-time", 1, "retention.ms=1000");
        try (var p = producer()) {
            // #region old
            var eightDaysAgo = Instant.now().minus(Duration.ofDays(8));
            p.send(new ProducerRecord<>(week, 0, eightDaysAgo.toEpochMilli(), "A:R1", "늦게 온 반납")).get();
            // #endregion
            say("보존 7일인 토픽에 8일 전 시각으로 → 저장됨, 끝 번호 %d", end(week, 0));
            await(15, "삭제", () -> start(week, 0) == 1);
            say("  잠시 뒤 → 남은 줄 %d", all(week).size());

            long halfHour = Instant.now().plus(Duration.ofMinutes(30)).toEpochMilli();
            p.send(new ProducerRecord<>(second, 0, halfHour, "A:R1", "시계가 빠른 단말기")).get();
            Thread.sleep(4000);
            say("보존 1초인 토픽에 30분 뒤 시각으로 → 4초 뒤에도 남은 줄 %d", all(second).size());

            long twoHours = Instant.now().plus(Duration.ofHours(2)).toEpochMilli();
            try { p.send(new ProducerRecord<>(second, 0, twoHours, "A:R1", "시계가 더 빠른 단말기")).get(); }
            catch (ExecutionException e) { say("2시간 뒤 시각으로 → %s", e.getCause().getClass().getSimpleName()); }
        }
    }
}

package ch37;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.errors.StreamsUncaughtExceptionHandler.StreamThreadExceptionResponse;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.state.*;

/** 진짜 브로커에서 앱의 시계가 어떻게 되나요? 껐다 켤 때와, 2099년 레코드가 왔을 때를 봐요. */
public class AfterRestart {
    static String topic, app, closed; static StreamsBuilder b;

    public static void main(String[] args) throws Exception {
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "off");    // 앱이 멈출 때의 긴 로그는 끄고 이름만 적어요
        try (var p = producer()) {
            fresh(); say("%s%s%s", wide("[껐다 켜기] 온 것(반납한 시각)", 40), wide("12월 1일의 칸", 16), "버린 레코드");
            step("1일 10:00, 2일 09:00, 1일 23:58", p, "", "2026-12-01T10:00:00", "2026-12-02T09:00:00", "2026-12-01T23:58:00");
            step("껐다 켜고, 1일 23:59", p, "", "2026-12-01T23:59:00");
            wipe(app); step("새 서버에서 켜고, 1일 23:59", p, "", "2026-12-01T23:59:00");
            step("껐다 켜고, 2일 09:01", p, "", "2026-12-02T09:01:00");
            say("마감 토픽에 나온 것 %s", all(closed).stream().map(r -> r.key() + " " + r.value()).toList());

            fresh(); say("%n[2099년, 기본 설정]");
            step("1일 10:00", p, "", "2026-12-01T10:00:00");
            step("2099년", p, "", "2099-01-01T00:00:00");
            step("다시 켜고, 1일 12:00", p, "", "2026-12-01T12:00:00");

            // #region allow
            // 내부 토픽이 먼 미래의 시각도 받게 해요. Kafka 3.x의 기본값과 같아요
            String anyTime = "topic.message.timestamp.after.max.ms=" + Long.MAX_VALUE;
            // #endregion
            fresh(); say("%n[2099년, 먼 미래도 받는 설정]");
            step("1일 10:00, 2099년, 1일 12:00", p, anyTime, "2026-12-01T10:00:00", "2099-01-01T00:00:00", "2026-12-01T12:00:00");
            step("다시 켜고, 1일 12:01", p, anyTime, "2026-12-01T12:01:00");
        }
    }
    static void fresh() throws Exception {
        topic = topic("returns", 1); closed = topic("closed", 1, "retention.ms=-1"); app = group("clock"); b = new StreamsBuilder();
        // #region count
        b.stream(topic, Consumed.<String, String>with(new WhichDay.ReturnedAt()))
         .groupByKey()
         .windowedBy(new KoreanDay(Grace.WAIT))              // 유예 10분
         .count(Materialized.<String, Long, WindowStore<Bytes, byte[]>>
                 as("days").withKeySerde(Serdes.String())
                 .withRetention(Duration.ofDays(7)))
         .suppress(Suppressed.untilWindowCloses(
                 Suppressed.BufferConfig.unbounded()))
         .toStream((day, n) -> Grace.date(day.window().startTime()).toString())
         .mapValues(n -> n + "건 마감")
         .to(closed);
        // #endregion
    }
    static void step(String what, KafkaProducer<String, String> p, String more, String... times) throws Exception {
        for (String t : times) send(p, topic, 0, "A", "E " + t + "+09:00");
        var s = new KafkaStreams(b.build(), settings(app, more.isEmpty() ? new Object[0] : more.split("="))); Throwable[] broke = {null};
        s.setUncaughtExceptionHandler(e -> { broke[0] = e; return StreamThreadExceptionResponse.SHUTDOWN_CLIENT; });
        s.start(); await(30, what, () -> broke[0] != null || s.state() == KafkaStreams.State.RUNNING && caught(app, topic));
        if (broke[0] != null) { Throwable e = broke[0]; while (e.getCause() != null) e = e.getCause(); say("%s앱이 멈춤: %s", wide(what, 40), e.getClass().getSimpleName()); }
        else {
            Long n = null; try (var it = s.store(StoreQueryParameters.fromNameAndType("days", QueryableStoreTypes.<String, Long>windowStore())).all()) { while (it.hasNext()) { var kv = it.next(); if (Grace.date(kv.key.window().startTime()).toString().equals("2026-12-01")) n = kv.value; } }
            say("%s%s%.0f", wide(what, 40), wide(n == null ? "없음" : n + "건", 16), s.metrics().entrySet().stream().filter(e -> e.getKey().name().equals("dropped-records-total")).mapToDouble(e -> (double) e.getValue().metricValue()).sum());
        }
        s.close(CloseOptions.groupMembershipOperation(CloseOptions.GroupMembershipOperation.LEAVE_GROUP));   // 그룹에서 바로 나가서 다시 켤 때 안 기다려요
    }
}

package pebble.exercise;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import pebble.LabTest;
import pebble.lab.Observation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 9부 연습문제의 답을 실제로 실행해요. */
class ExercisePart9Test extends LabTest {

    @Test @DisplayName("32: 결제일 기준 매출에는 결제 시각이 필요하다")
    void byPaymentDay() {
        Observation log = Observation.start("ex-32");
        tx.executeWithoutResult(s -> {
            // #region ex32
            jdbc.execute("create temporary table payment_time (attempt_id varchar(24) primary key, captured_utc timestamp(0) not null)");
            Map.of("P02", "2026-05-18 01:00:00", "P03", "2026-05-18 15:30:00",      // P03은 한국 시각으로 19일이에요
                   "P04", "2026-05-18 02:00:00", "P05", "2026-05-18 10:00:00")
                    .forEach((id, at) -> jdbc.update("insert into payment_time values (?, " + "timestamp '" + at + "')", id));
            String byDay = """
                    select coalesce(sum(p.amount_krw), 0)
                    from payment_attempt p join payment_time t on t.attempt_id = p.attempt_id
                    where p.tenant_id = 'A' and p.pay_state = 'CAPTURED'
                      and t.captured_utc >= timestamp '%s' and t.captured_utc < timestamp '%s'""";
            // #endregion
            Integer day18 = jdbc.queryForObject(byDay.formatted("2026-05-17 15:00:00", "2026-05-18 15:00:00"), Integer.class);
            Integer day19 = jdbc.queryForObject(byDay.formatted("2026-05-18 15:00:00", "2026-05-19 15:00:00"), Integer.class);
            log.line("5월 18일에 결제된 금액 %,d원", day18).line("5월 19일에 결제된 금액 %,d원", day19).line("5월 18일에 시작한 대여의 결제 %,d원", 2_200).save();
            assertThat(day18).isEqualTo(1_800);
            assertThat(day19).isEqualTo(400);
            jdbc.execute("drop table payment_time");
        });
    }
}

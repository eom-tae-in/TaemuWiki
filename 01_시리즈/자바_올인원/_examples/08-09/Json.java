import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.*;
import java.util.*;

/** Jackson 2.x와 java.time — 모듈, 숫자 vs 문자열, 그리고 사라지는 시간대 */
public class Json {
    public record Order(Instant orderedAt, LocalDate deliveryDate, ZonedDateTime meeting, OffsetDateTime paidAt) {}

    public static void main(String[] args) throws Exception {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        Order o = new Order(Instant.parse("2026-10-23T07:30:00Z"), LocalDate.of(2026, 10, 25),
                ZonedDateTime.of(2026, 11, 2, 9, 0, 0, 0, seoul), OffsetDateTime.of(2026, 10, 23, 16, 31, 0, 0, ZoneOffset.ofHours(9)));

        // ① 모듈 없이
        try { new ObjectMapper().writeValueAsString(o); }
        catch (Exception e) { System.out.println("① 모듈 없음 → " + e.getMessage().lines().findFirst().orElse("").replaceAll(" \\(through.*", "")); }

        // ② 모듈만 등록 (2.x 기본값: WRITE_DATES_AS_TIMESTAMPS = true)
        ObjectMapper m = new ObjectMapper().registerModule(new JavaTimeModule());
        System.out.println("② 기본값  → " + m.writeValueAsString(o));

        // ③ 문자열(ISO)로
        ObjectMapper iso = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        String json = iso.writeValueAsString(o);
        System.out.println("③ ISO     → " + json);

        // ④ 다시 읽으면 시간대·오프셋은?
        Order back = iso.readValue(json, Order.class);
        System.out.println("④ 읽기    → meeting=" + back.meeting() + ", paidAt=" + back.paidAt()
                + " | 원래와 isEqual? " + back.meeting().isEqual(o.meeting()) + ", equals? " + back.meeting().equals(o.meeting()));

        // ⑤ 시간대를 지키려면
        ObjectMapper keep = iso.copy().enable(SerializationFeature.WRITE_DATES_WITH_ZONE_ID)
                .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE);
        String json2 = keep.writeValueAsString(o);
        Order back2 = keep.readValue(json2, Order.class);
        System.out.println("⑤ 보존    → meeting=" + back2.meeting() + ", paidAt=" + back2.paidAt() + " | equals? " + back2.meeting().equals(o.meeting()));
    }
}

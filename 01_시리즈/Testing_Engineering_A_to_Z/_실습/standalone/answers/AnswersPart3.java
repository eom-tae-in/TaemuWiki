import java.time.*;

/** 연습문제 11의 답을 실행으로 확인해요. java AnswersPart3.java */
public class AnswersPart3 {
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    /** 틀린 코드: 컴퓨터의 시간대로 오늘을 구해요. */
    static boolean wrong(LocalDate issued, Instant now, ZoneId computer) {
        return !LocalDate.ofInstant(now, computer).isAfter(issued.plusDays(6));
    }
    /** 고친 코드: 약속한 시간대로 끝나는 순간을 구해 순간끼리 비교해요. */
    static boolean right(LocalDate issued, Instant now) {
        return now.isBefore(issued.plusDays(7).atStartOfDay(SEOUL).toInstant());
    }

    public static void main(String[] args) {
        LocalDate issued = LocalDate.parse("2026-05-18");
        for (String t : new String[]{"2026-05-24T23:59:59+09:00", "2026-05-25T00:00:00+09:00", "2026-05-25T08:59:59+09:00", "2026-05-25T09:00:00+09:00"}) {
            Instant now = OffsetDateTime.parse(t).toInstant();
            System.out.printf("%s 고친 코드 %s | 한국 컴퓨터 %s | UTC 컴퓨터 %s%n", t, use(right(issued, now)), use(wrong(issued, now, SEOUL)), use(wrong(issued, now, ZoneOffset.UTC)));
        }
    }
    static String use(boolean b) { return b ? "사용 가능" : "만료"; }
}

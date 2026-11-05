import java.util.*;

/** java.util.Date와 Calendar의 설계 문제들 */
public class DateProblems {
    @SuppressWarnings("deprecation")
    public static void main(String[] args) {
        // ① 1900년 기준 연도 + 0부터 세는 달
        Date d = new Date(2026, 10, 23);             // "2026년 10월 23일"을 의도
        System.out.println("① new Date(2026, 10, 23) = " + d);
        System.out.println("   getYear() = " + new Date(126, 9, 23).getYear() + "  (2026년인데 126)");

        // ② Date는 시간대가 없는데, toString은 JVM 기본 시간대로 찍는다
        Date instant = new Date(1792740600000L);    // 2026-10-23T07:30:00Z
        TimeZone saved = TimeZone.getDefault();
        for (String z : new String[]{"Asia/Seoul", "America/New_York", "UTC"}) {
            TimeZone.setDefault(TimeZone.getTimeZone(z));
            System.out.println("② 기본 시간대 " + z + " → " + instant + "   getTime=" + instant.getTime());
        }
        TimeZone.setDefault(saved);

        // ③ 가변: 넘겨준 Date를 받는 쪽이 바꿀 수 있다
        Date start = new Date(1792740600000L);
        Meeting m = new Meeting(start);
        start.setTime(0);                             // 호출자가 원본을 바꾸면…
        System.out.println("③ 생성 후 원본 변경 → 회의 시작 = " + m.start.getTime() + "  (0이 됨!)");

        // ④ Calendar: 달 상수는 0부터, 그리고 관대한(lenient) 계산
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Seoul"), Locale.KOREA);
        c.clear();
        c.set(2026, 1, 30);                           // 2월 30일?
        System.out.printf("④ Calendar.OCTOBER = %d, set(2026, 1, 30) → %tF (2월 30일이 3월 2일로)%n", Calendar.OCTOBER, c);
        c.setLenient(false);
        c.clear();
        c.set(2026, 1, 30);
        try { c.getTime(); } catch (IllegalArgumentException e) { System.out.println("   setLenient(false) → " + e); }

        // ⑤ Calendar.getInstance()는 로캘에 따라 다른 달력을 준다
        Calendar th = Calendar.getInstance(Locale.forLanguageTag("th-TH"));
        th.setTimeInMillis(1792740600000L);
        System.out.println("⑤ th-TH 로캘: " + th.getClass().getSimpleName() + ", YEAR = " + th.get(Calendar.YEAR)
                + " / ko-KR: " + Calendar.getInstance(Locale.KOREA).getClass().getSimpleName());

        // ⑥ 그레고리력 전환: 1582년 10월 5~14일은 GregorianCalendar에 없다
        GregorianCalendar g = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        g.clear();
        g.set(1582, Calendar.OCTOBER, 10);
        System.out.printf("⑥ GregorianCalendar 1582-10-10 → %tF  /  java.time LocalDate.of(1582,10,10) = %s%n",
                g, java.time.LocalDate.of(1582, 10, 10));
    }

    static class Meeting {
        final Date start;                              // final이어도 안의 값은 바뀐다
        Meeting(Date start) { this.start = start; }   // ❌ 방어적 복사 없음
    }
}

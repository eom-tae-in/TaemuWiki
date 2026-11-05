import java.time.Instant;
import java.util.*;

/**
 * 04-20 실습 — 불변 객체: 가변 부품이 새는 두 구멍과 방어적 복사, record의 얕은 불변
 *   java Immutables.java
 */
public class Immutables {
    // ❌ final 필드뿐인 "불변처럼 보이는" 클래스
    static final class LeakyPeriod {
        private final Date start, end;
        LeakyPeriod(Date start, Date end) {
            if (start.after(end)) throw new IllegalArgumentException("시작이 끝보다 늦음");
            this.start = start; this.end = end;                      // 받은 걸 그대로 저장
        }
        Date start() { return start; }                               // 내부 걸 그대로 반환
        Date end() { return end; }
        @Override public String toString() { return start.getTime() + "~" + end.getTime(); }
    }

    // ✅ 방어적 복사: 받을 때 복사 → 그다음 검사, 줄 때도 복사
    static final class SafePeriod {
        private final Date start, end;
        SafePeriod(Date start, Date end) {
            this.start = new Date(start.getTime());                   // 먼저 복사하고
            this.end = new Date(end.getTime());
            if (this.start.after(this.end)) throw new IllegalArgumentException("시작이 끝보다 늦음");   // 복사본으로 검사
        }
        Date start() { return new Date(start.getTime()); }
        Date end() { return new Date(end.getTime()); }
        @Override public String toString() { return start.getTime() + "~" + end.getTime(); }
    }

    // ✅✅ 처음부터 불변 부품(Instant)을 쓰면 복사도 필요 없음
    record Period(Instant start, Instant end) {
        Period {
            if (start.isAfter(end)) throw new IllegalArgumentException("시작이 끝보다 늦음");
        }
    }

    // record는 "얕은" 불변: 가변 부품은 직접 막아야
    record Team(String name, List<String> members) {}
    record SafeTeam(String name, List<String> members) {
        SafeTeam { members = List.copyOf(members); }                 // 간결 생성자에서 불변 복사
    }

    public static void main(String[] args) {
        Date s = new Date(1000), e = new Date(2000);
        LeakyPeriod lp = new LeakyPeriod(s, e);
        e.setTime(0);                                                 // 구멍 1: 넘겨준 원본을 나중에 바꿈
        lp.start().setTime(5000);                                     // 구멍 2: 받은 내부 객체를 바꿈
        System.out.println("LeakyPeriod: " + lp + "   ← 시작 > 끝, 불변식 깨짐");

        Date s2 = new Date(1000), e2 = new Date(2000);
        SafePeriod sp = new SafePeriod(s2, e2);
        e2.setTime(0); sp.start().setTime(5000);
        System.out.println("SafePeriod : " + sp + "   ← 그대로");

        Period p = new Period(Instant.ofEpochSecond(1), Instant.ofEpochSecond(2));
        Period later = new Period(p.start(), p.end().plusSeconds(60));   // 바꾸는 대신 새 객체
        System.out.println("Period     : " + p + " / 새 객체: " + later);

        List<String> names = new ArrayList<>(List.of("민지", "태인"));
        Team t = new Team("백엔드", names);
        SafeTeam st = new SafeTeam("백엔드", names);
        names.add("몰래 추가");
        System.out.println("record Team     members = " + t.members() + "   ← 원본 리스트를 공유");
        System.out.println("record SafeTeam members = " + st.members());
        try { st.members().add("x"); } catch (UnsupportedOperationException ex) { System.out.println("SafeTeam.members().add → " + ex.getClass().getSimpleName()); }

        // 읽기 전용 "창" vs 불변 "복사본"
        List<String> src = new ArrayList<>(List.of("a"));
        List<String> view = Collections.unmodifiableList(src), copy = List.copyOf(src);
        src.add("b");
        System.out.println("unmodifiableList = " + view + ", List.copyOf = " + copy + "   ← 창은 원본 변화를 따라감");

        String str = "  hello  ";
        str.trim();                                                    // 결과를 버림!
        System.out.println("trim() 결과를 버리면: [" + str + "] / 받으면: [" + str.trim() + "]");
    }
}

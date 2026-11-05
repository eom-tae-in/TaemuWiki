import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 04-14 실습 — 추상 클래스와 인터페이스를 함께 쓰는 정석: 인터페이스(약속) + 골격 추상 클래스(편의)
 *   java Choose.java
 */
public class Choose {
    // 1) 서로 관계없는 타입들이 같은 "능력"을 공유 → 인터페이스
    static <T extends Comparable<T>> T max(List<T> xs) {
        T best = xs.get(0);
        for (T x : xs) if (x.compareTo(best) > 0) best = x;
        return best;
    }

    // 2) 공개 약속은 인터페이스로
    interface Notifier {
        void send(String to, String msg);
        default void sendAll(List<String> to, String msg) { for (String t : to) send(t, msg); }
    }
    // 3) 구현체들이 공유하는 "상태 + 공통 절차"는 골격 추상 클래스로 (선택 사항)
    static abstract class AbstractNotifier implements Notifier {
        private final List<String> sentLog = new ArrayList<>();       // 상태: 인터페이스는 못 가짐
        protected AbstractNotifier() {}
        @Override public final void send(String to, String msg) {      // 공통 절차 고정
            if (to == null || to.isBlank()) throw new IllegalArgumentException("수신자 없음");
            deliver(to, msg);
            sentLog.add(to);
        }
        protected abstract void deliver(String to, String msg);         // 바뀌는 단계
        public List<String> sentLog() { return List.copyOf(sentLog); }
    }
    static class EmailNotifier extends AbstractNotifier {
        @Override protected void deliver(String to, String msg) { System.out.println("  [메일] " + to + " ← " + msg); }
    }

    public static void main(String[] args) {
        System.out.println("  max(문자열) = " + max(List.of("사과", "포도", "배")));
        System.out.println("  max(정수)   = " + max(List.of(3, 9, 4)));
        System.out.println("  max(날짜)   = " + max(List.of(LocalDate.of(2025, 9, 16), LocalDate.of(2026, 9, 15))));

        EmailNotifier email = new EmailNotifier();
        email.sendAll(List.of("a@ex.com", "b@ex.com"), "배포 완료");
        System.out.println("  보낸 기록: " + email.sentLog());

        Notifier sms = (to, msg) -> System.out.println("  [문자] " + to + " ← " + msg);   // 골격 없이 람다로도 가능
        sms.send("010-1234-5678", "인증번호 4821");
    }
}

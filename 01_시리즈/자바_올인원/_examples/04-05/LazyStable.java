import java.util.function.Supplier;

/**
 * 04-05 🔬 — static 필드를 "처음 쓸 때 한 번만" 계산하기: StableValue (JDK 25 Preview, JEP 502)
 *   java --enable-preview --source 25 LazyStable.java
 *   (JDK 26부터는 이름이 LazyConstant로 바뀌어 Preview 진행 중: JEP 526 → 27의 JEP 531)
 */
public class LazyStable {
    static class Report {
        Report() { System.out.println("    (비싼 Report 생성!)"); }
    }

    static final Supplier<Report> REPORT = StableValue.supplier(Report::new);   // 아직 안 만듦

    public static void main(String[] args) {
        System.out.println("1) 프로그램 시작 — Report는 아직 없음");
        System.out.println("2) 첫 사용: " + (REPORT.get() != null));
        System.out.println("3) 두 번째 사용: " + (REPORT.get() == REPORT.get()) + " (같은 객체, 다시 안 만듦)");
    }
}

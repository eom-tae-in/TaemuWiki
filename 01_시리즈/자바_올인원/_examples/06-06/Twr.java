import java.util.*;

/** try-with-resources: 여는 순서, 닫는 순서, 억제된 예외 */
public class Twr {
    static final List<String> log = new ArrayList<>();

    static class Res implements AutoCloseable {
        final String name; final boolean failOnClose;
        Res(String name, boolean failOnOpen, boolean failOnClose) {
            if (failOnOpen) { log.add(name + " 열기 실패"); throw new IllegalStateException(name + " 열기 실패"); }
            this.name = name; this.failOnClose = failOnClose;
            log.add(name + " 열림");
        }
        void use(boolean fail) {
            log.add(name + " 사용");
            if (fail) throw new IllegalStateException(name + " 사용 중 실패");
        }
        @Override public void close() {
            log.add(name + " 닫힘");
            if (failOnClose) throw new IllegalArgumentException(name + " 닫기 실패");
        }
    }

    static void run(String label, boolean failBody, boolean aCloseFail, boolean bCloseFail, boolean bOpenFail) {
        log.clear();
        try (Res a = new Res("A", false, aCloseFail);
             Res b = new Res("B", bOpenFail, bCloseFail)) {
            b.use(failBody);
            log.add("본문 끝");
        } catch (RuntimeException e) {
            log.add("catch(" + e.getMessage() + ", 억제 " + Arrays.stream(e.getSuppressed()).map(Throwable::getMessage).toList() + ")");
        } finally {
            log.add("finally");
        }
        System.out.println(label + "\n    " + String.join(" → ", log));
    }

    public static void main(String[] args) {
        run("① 정상: 닫기는 연 순서의 반대", false, false, false, false);
        run("② 본문 실패: 닫기가 catch보다 먼저", true, false, false, false);
        run("③ 본문 실패 + 닫기 둘 다 실패: 주 예외는 본문, 닫기 예외는 억제됨", true, true, true, false);
        run("④ 본문 정상 + 닫기 둘 다 실패: 먼저 닫힌 B의 예외가 주 예외", false, true, true, false);
        run("⑤ B 열기 실패: 이미 열린 A만 닫힘", false, false, false, true);

        // ⑥ null 자원은 close를 부르지 않아요
        log.clear();
        try (Res nothing = null) { log.add("null 자원으로 본문 실행"); }
        System.out.println("⑥ null 자원\n    " + String.join(" → ", log));

        // ⑦ JDK 9+: 바깥에서 만든 effectively final 변수를 그대로 자원으로
        log.clear();
        Res outside = new Res("C", false, false);
        try (outside) { outside.use(false); }
        System.out.println("⑦ 바깥 변수를 자원으로 (JDK 9+)\n    " + String.join(" → ", log));
    }
}

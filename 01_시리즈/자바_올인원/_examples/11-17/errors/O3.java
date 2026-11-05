import java.util.*;
// O3: Optional은 값 기반 클래스 — 잠금으로 쓰면 경고
class O3 {
    final Optional<String> lock = Optional.of("x");
    void f() {
        synchronized (lock) { System.out.println("잠금"); }
    }
}

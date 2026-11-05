package shop;

import mini.*;
import org.opentest4j.AssertionFailedError;

// 미니 엔진으로 도는 테스트 클래스
public class CalcTests {
    private int base;

    @MiniBeforeEach void setUp() { base = 10; }

    @MiniTest void 더하기() { check(15, base + 5); }
    @MiniTest void 일부러_틀림() { check(16, base + 5); }
    @MiniTest void 예외가_남() { throw new IllegalStateException("재고 없음"); }
    @MiniTest @MiniValues({ 1, 2, 3 }) void 양수(int n) { if (n <= 0) throw new AssertionFailedError("양수 아님"); check(true, n % 3 != 0); }

    static void check(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionFailedError("값이 다름", expected, actual);   // IDE가 비교 창을 띄우는 그 예외
    }
}

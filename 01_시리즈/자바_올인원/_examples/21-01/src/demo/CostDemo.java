package demo;

import java.util.logging.*;

// 꺼진 로그의 비용: 문자열 만들기, toString, 인자 계산
public class CostDemo {
    static int toStrings, computes;
    record Order(String id) { @Override public String toString() { toStrings++; return "Order[" + id + "]"; } }
    static Order compute() { computes++; return new Order("A-17"); }

    public static void main(String[] a) {
        Logger jul = Logger.getLogger("cost");                       // FINE은 꺼져 있음
        org.slf4j.Logger slf = org.slf4j.LoggerFactory.getLogger("cost");   // DEBUG는 꺼져 있음
        Order o = new Order("B-2");
        int n = 1000;
        String[] rows = { "JUL 문자열 더하기", "JUL Supplier 람다", "JUL isLoggable 검사", "SLF4J {} 자리표시자", "SLF4J {} + 인자로 compute()" };
        for (int k = 0; k < rows.length; k++) {
            toStrings = 0; computes = 0;
            for (int i = 0; i < n; i++) {
                switch (k) {
                    case 0 -> jul.fine("주문 " + o);
                    case 1 -> jul.fine(() -> "주문 " + o);
                    case 2 -> { if (jul.isLoggable(Level.FINE)) jul.fine("주문 " + o); }
                    case 3 -> slf.debug("주문 {}", o);
                    case 4 -> slf.debug("주문 {}", compute());
                }
            }
            System.out.printf("%-26s toString %4d번, compute() %4d번 (호출 %d번)%n", rows[k], toStrings, computes, n);
        }
    }
}

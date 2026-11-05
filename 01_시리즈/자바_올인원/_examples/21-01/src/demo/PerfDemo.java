package demo;

import java.io.OutputStream;
import java.util.logging.*;

// 켜진 로그의 비용: 형식에 "호출한 클래스·메서드"를 넣으면 기록마다 스택을 훑음
public class PerfDemo {
    public static void main(String[] a) {
        Logger log = Logger.getLogger("perf");
        log.setUseParentHandlers(false);
        String[][] formats = { { "레벨·메시지만", "[%4$s] %5$s%n" }, { "+ 호출 위치(%2$s)", "[%4$s] %2$s %5$s%n" } };
        int n = 200_000;
        for (int round = 0; round < 3; round++) {
            for (String[] f : formats) {
                StreamHandler h = new StreamHandler(OutputStream.nullOutputStream(), new SimpleFormatter() {
                    @Override public String format(LogRecord r) {
                        String src = f[1].contains("%2$s") ? r.getSourceClassName() + " " + r.getSourceMethodName() : "";
                        return String.format(f[1], null, src, r.getLoggerName(), r.getLevel().getName(), formatMessage(r), "");
                    }
                });
                log.addHandler(h);
                long t = System.nanoTime();
                for (int i = 0; i < n; i++) log.info("주문 처리");
                long ns = (System.nanoTime() - t) / n;
                log.removeHandler(h);
                if (round == 2) System.out.printf("%-18s %,d ns/건%n", f[0], ns);
            }
        }
    }
}

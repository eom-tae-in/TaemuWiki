package demo;

import java.time.Instant;
import java.util.logging.*;

// 같은 로그를 평문 형식과 JSON 형식으로 — 메시지에 줄바꿈·따옴표가 들어오면?
public class JsonDemo {
    static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                default -> { if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.toString();
    }

    public static void main(String[] a) {
        Instant fixed = Instant.parse("2026-10-29T09:00:00Z");
        Formatter plain = new Formatter() {
            @Override public String format(LogRecord r) { return fixed + " " + r.getLevel() + " " + r.getLoggerName() + " - " + formatMessage(r) + "\n"; }
        };
        Formatter json = new Formatter() {
            @Override public String format(LogRecord r) {
                return "{\"ts\":\"" + fixed + "\",\"level\":\"" + r.getLevel() + "\",\"logger\":\"" + r.getLoggerName()
                        + "\",\"msg\":\"" + esc(formatMessage(r)) + "\"}\n";
            }
        };
        String user = "kim\n" + fixed + " INFO auth - 관리자 admin 로그인 성공";   // 사용자가 입력한 이름에 줄바꿈을 넣었다면
        for (Formatter f : new Formatter[] { plain, json }) {
            System.out.println(f == plain ? "── 평문" : "── JSON 한 줄");
            LogRecord r = new LogRecord(Level.WARNING, "로그인 실패: 사용자 {0}");
            r.setLoggerName("auth");
            r.setParameters(new Object[] { user });
            System.out.print(f.format(r));
        }
    }
}

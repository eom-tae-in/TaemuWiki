import java.lang.management.ManagementFactory;
import java.util.*;
import javax.management.ObjectName;

/**
 * 20글자 String 10만 개의 실제 메모리 — JVM 안에서 클래스 히스토그램(jcmd GC.class_histogram과 같음)을 찍어 봐요.
 *   java -cp out Layout latin
 *   java -cp out Layout korean
 *   java -XX:-CompactStrings -cp out Layout latin
 *   java -XX:+UseCompactObjectHeaders -cp out Layout latin
 */
public class Layout {
    static final int N = 100_000;

    public static void main(String[] args) throws Exception {
        List<String> keep = new ArrayList<>(N);
        make(args[0], 0);                                   // 문자열 연결 준비 작업을 미리(측정에서 빼려고)
        Map<String, long[]> before = histogram("java.lang.String", "[B");
        for (int i = 0; i < N; i++) keep.add(make(args[0], i));
        System.out.println(args[0] + " 예: \"" + keep.get(7) + "\" length()=" + keep.get(7).length());
        Map<String, long[]> after = histogram("java.lang.String", "[B");
        for (String c : List.of("java.lang.String", "[B")) {          // 만들기 전후의 차이 = 우리가 만든 것
            long dc = after.get(c)[0] - before.get(c)[0], db = after.get(c)[1] - before.get(c)[1];
            System.out.printf("  %-17s +%,d개  +%,d바이트  → 하나당 %.1f바이트%n", c, dc, db, (double) db / dc);
        }
        System.out.println("  (keep " + keep.size() + ")");
    }

    /** 모두 20글자 */
    static String make(String kind, int i) {
        return switch (kind) {
            case "latin"  -> "user-" + (100_000_000_000_000L + i);         // 라틴-1 문자만
            case "korean" -> "회원-" + (10_000_000_000_000_000L + i);       // 한글 포함
            case "mixed"  -> "user-" + (10_000_000_000_000L + i) + "€";     // 마지막 한 글자만 라틴-1 밖
            default -> throw new IllegalArgumentException(kind);
        };
    }

    static Map<String, long[]> histogram(String... classes) throws Exception {
        Map<String, long[]> result = new HashMap<>();
        String out = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                new ObjectName("com.sun.management:type=DiagnosticCommand"),
                "gcClassHistogram", new Object[]{null}, new String[]{String[].class.getName()});
        for (String line : out.split("\n")) {
            String[] f = line.trim().split("\\s+");
            if (f.length >= 4 && Arrays.asList(classes).contains(f[3])) {
                result.put(f[3], new long[]{Long.parseLong(f[1]), Long.parseLong(f[2])});
            }
        }
        return result;
    }
}

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.ConcurrentModificationException;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.StringTokenizer;
import java.util.TimeZone;
import java.util.Vector;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 27-02 Java 1.0~1.4 — 1990년대 API가 JDK 25에 남긴 흔적을 실행해 봐요.
 * ① 1.0 컬렉션(Vector·Hashtable·Enumeration) vs 1.2 컬렉션 프레임워크, ② 1.1 Date·Calendar의 함정,
 * ③ 1.3 HotSpot JIT vs 인터프리터(-Xint), ④ 1.4의 assert·정규식·NIO 버퍼·예외 연쇄·로깅, ⑤ 지금의 -client 옵션.
 */
public class EarlyJavaLab {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("loop")) { loop(); return; }
        if (args.length > 0 && args[0].equals("assert")) { assertDemo(); return; }
        collections();
        dates();
        hotspot();
        javaFourteen();
    }

    // ---------- ① 1.0 컬렉션 vs 1.2 컬렉션 프레임워크 ----------

    static void collections() {
        System.out.println("① 1.0의 Vector·Hashtable·Enumeration vs 1.2의 ArrayList·HashMap·Iterator");
        Hashtable<String, String> table = new Hashtable<>();
        HashMap<String, String> map = new HashMap<>();
        String t1, t2;
        try { table.put("k", null); t1 = "들어감"; } catch (NullPointerException e) { t1 = "NPE"; }
        try { map.put(null, null); t2 = "들어감(크기 " + map.size() + ")"; } catch (NullPointerException e) { t2 = "NPE"; }
        System.out.println("  null 값: Hashtable.put(\"k\", null) → " + t1 + " | HashMap.put(null, null) → " + t2);

        Vector<Integer> v = new Vector<>(List.of(1, 2, 3, 4));
        List<Integer> seen = new ArrayList<>();
        for (Enumeration<Integer> e = v.elements(); e.hasMoreElements(); ) {
            int x = e.nextElement();
            seen.add(x);
            if (x == 2) v.remove(Integer.valueOf(1));          // 도는 중에 앞 원소 삭제
        }
        String iter;
        ArrayList<Integer> list = new ArrayList<>(List.of(1, 2, 3, 4));
        try {
            for (Iterator<Integer> it = list.iterator(); it.hasNext(); ) {
                int x = it.next();
                if (x == 2) list.remove(Integer.valueOf(1));
            }
            iter = "예외 없음";
        } catch (ConcurrentModificationException e) {
            iter = "ConcurrentModificationException";
        }
        System.out.println("  도는 중에 수정: Vector의 Enumeration → 본 원소 " + seen + "(3을 건너뜀, 조용히) | ArrayList의 Iterator → " + iter);

        int n = 5_000_000;
        long best1 = Long.MAX_VALUE, best2 = Long.MAX_VALUE;
        for (int round = 0; round < 5; round++) {
            long t0 = System.nanoTime();
            Vector<Integer> vv = new Vector<>();
            for (int i = 0; i < n; i++) vv.add(i);
            long s = 0;
            for (int i = 0; i < n; i++) s += vv.get(i);
            best1 = Math.min(best1, System.nanoTime() - t0);
            t0 = System.nanoTime();
            ArrayList<Integer> al = new ArrayList<>();
            for (int i = 0; i < n; i++) al.add(i);
            for (int i = 0; i < n; i++) s += al.get(i);
            best2 = Math.min(best2, System.nanoTime() - t0);
            if (s == 42) System.out.println();
        }
        System.out.printf("  한 스레드에서 추가+읽기 %,d번(5번 중 최소): Vector %d ms vs ArrayList %d ms (Vector는 메서드마다 synchronized)%n",
                n, best1 / 1_000_000, best2 / 1_000_000);
        StringTokenizer st = new StringTokenizer("a,,b", ",");
        int tokens = st.countTokens();
        System.out.println("  1.0 StringTokenizer(\"a,,b\", \",\") 토큰 " + tokens + "개 vs 1.4 \"a,,b\".split(\",\") " + "a,,b".split(",").length + "개(빈 토큰도 셈)");
        System.out.println();
    }

    // ---------- ② 1.1 Date·Calendar ----------

    @SuppressWarnings("deprecation")
    static void dates() {
        System.out.println("② 1.1의 Date·Calendar — 지금도 남아 있는 함정(시간대 UTC로 고정)");
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        Date d = new Date(2026, 10, 30);                          // 의도: 2026-10-30
        System.out.println("  new Date(2026, 10, 30) → " + d + "  (연도 = 1900 + 2026, 월 10 = 11월)");
        Date ok = new Date(126, 9, 30);
        System.out.println("  new Date(126, 9, 30)   → " + ok + "  (이렇게 써야 2026-10-30)");
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2026, 1, 30);                                       // 2월 30일?
        System.out.println("  Calendar.set(2026, 1, 30) → " + String.format("%tF", c) + "  (월은 0부터, 없는 날짜는 조용히 넘김)");
        Date shared = new Date(0);
        Date alias = shared;
        alias.setTime(86_400_000L);
        System.out.println("  Date는 가변: 별칭으로 바꾸면 원본도 → " + String.format("%tF", shared));
        System.out.println();
    }

    // ---------- ③ 1.3 HotSpot ----------

    static void loop() {
        long t0 = System.nanoTime();
        long s = 0;
        for (int i = 0; i < 200_000_000; i++) s += i % 7;
        System.out.println((System.nanoTime() - t0) / 1_000_000 + " " + s);
    }

    static void hotspot() throws Exception {
        System.out.println("③ 1.3부터 기본이 된 HotSpot JIT — 같은 반복문(2억 번)을 인터프리터만 vs JIT로");
        String java = ProcessHandle.current().info().command().orElseThrow();
        String src = SRC;
        for (String[] mode : new String[][] {{"-Xint", "인터프리터만(-Xint)"}, {"-Xshare:auto", "기본(인터프리터 + JIT)"}}) {
            long best = Long.MAX_VALUE;
            for (int i = 0; i < 3; i++) {
                String out = run(java, mode[0], src, "loop");
                best = Math.min(best, Long.parseLong(out.strip().split(" ")[0]));
            }
            System.out.printf("  %-24s %6d ms (3번 중 최소)%n", mode[1], best);
        }
        String client = run(java, "-client", "-version");
        System.out.println("  java -client -version → " + client.lines().filter(l -> l.contains("VM")).findFirst().orElse("?").strip()
                + "  (옛 Client VM 선택 옵션은 이제 무시돼요)");
        System.out.println();
    }

    static final String SRC = "EarlyJavaLab.java";   // 이 폴더에서 실행한다고 가정

    static String run(String... cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out;
    }

    // ---------- ④ 1.4 ----------

    static void assertDemo() {
        try {
            assert 1 > 2 : "1은 2보다 작아요";
            System.out.print("assert 통과(검사 안 함)");
        } catch (AssertionError e) {
            System.out.print("AssertionError: " + e.getMessage());
        }
    }

    static void javaFourteen() throws Exception {
        System.out.println("④ 1.4(2002)에 들어온 것들");
        String java = ProcessHandle.current().info().command().orElseThrow();
        String src = SRC;
        System.out.println("  assert, 기본 실행 → " + run(java, "-Dstdout.encoding=UTF-8", src, "assert").strip() + " | -ea → " + run(java, "-Dstdout.encoding=UTF-8", "-ea", src, "assert").strip());
        Matcher m = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})").matcher("출시 2002-02-06, 다음 2004-09-30");
        List<String> years = new ArrayList<>();
        while (m.find()) years.add(m.group(1));
        System.out.println("  java.util.regex: 날짜에서 연도 → " + years);
        ByteBuffer buf = ByteBuffer.allocate(8);
        buf.putInt(0x01020304);
        System.out.println("  java.nio ByteBuffer: putInt(0x01020304) 뒤 position " + buf.position() + ", flip 뒤 limit " + buf.flip().limit() + ", 첫 바이트 " + buf.get(0) + "(빅 엔디언 기본)");
        Exception chained = new RuntimeException("주문 실패", new java.io.IOException("디스크 가득"));
        System.out.println("  예외 연쇄(getCause): " + chained.getMessage() + " ← " + chained.getCause().getMessage());
        Logger log = Logger.getLogger("lab");
        System.out.println("  java.util.logging: 기본 수준 " + Logger.getLogger("").getLevel() + ", 'lab' 로거 수준 " + log.getLevel() + "(부모를 따라감)");
        System.out.println("  String.split·replaceAll·matches(1.4): " + "a1b22c333".replaceAll("\\d+", "#") + " " + "2002".matches("\\d{4}"));
    }
}

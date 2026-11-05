import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 17-04 탈최적화와 OSR — 호출 지점에 오는 타입 수(단형·쌍형·메가모픽)와 속도, 프로파일 오염,
 * 가정이 깨질 때의 탈최적화 타임라인(CHA → 타입 확인 실패 → 메가모픽), 드물던 분기(unstable_if),
 * 뜨거운 예외의 스택 트레이스가 사라지는 현상(OmitStackTraceInFastThrow), OSR 타임라인을 재요.
 *   javac -d out Deopt.java && java -Dstdout.encoding=UTF-8 -cp out Deopt
 */
public class Deopt {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static String result(String... args) throws Exception {
        List<String> out = run(args);
        return out.stream().filter(l -> l.startsWith("RESULT")).findFirst().map(l -> l.substring(7)).orElse(String.join(" / ", out));
    }
    static final String DIAG = "-XX:+UnlockDiagnosticVMOptions";
    static volatile long sink;

    public static void main(String[] a) throws Throwable {
        if (a.length > 0) { child(a); return; }
        callSites();
        pollution();
        timeline();
        unstableIf();
        fastThrow();
        osr();
    }

    static void child(String[] a) throws Throwable {
        switch (a[0]) {
            case "shape" -> shapeChild(a[1], a.length > 2 && a[2].equals("pollute"));
            case "timeline" -> timelineChild();
            case "unstable" -> unstableChild();
            case "throw" -> throwChild(a[1]);
            case "osr" -> osrChild();
            case "osrTotal" -> osrTotalChild();
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // =============== ① 호출 지점에 오는 타입 수 ===============
    interface Shape { int area(); }
    static final class S0 implements Shape { final int w, h; S0(int w, int h) { this.w = w; this.h = h; } public int area() { return w * h; } }
    static final class S1 implements Shape { final int w, h; S1(int w, int h) { this.w = w; this.h = h; } public int area() { return w * h + 1; } }
    static final class S2 implements Shape { final int w, h; S2(int w, int h) { this.w = w; this.h = h; } public int area() { return w * h + 2; } }
    static final class S3 implements Shape { final int w, h; S3(int w, int h) { this.w = w; this.h = h; } public int area() { return w * h + 3; } }
    static final class S4 implements Shape { final int w, h; S4(int w, int h) { this.w = w; this.h = h; } public int area() { return w + h; } }
    static final class S5 implements Shape { final int w, h; S5(int w, int h) { this.w = w; this.h = h; } public int area() { return w - h; } }
    static final class S6 implements Shape { final int w, h; S6(int w, int h) { this.w = w; this.h = h; } public int area() { return w ^ h; } }
    static final class S7 implements Shape { final int w, h; S7(int w, int h) { this.w = w; this.h = h; } public int area() { return w | h; } }
    static Shape make(int t, int i) {
        return switch (t) {
            case 0 -> new S0(i, 3); case 1 -> new S1(i, 3); case 2 -> new S2(i, 3); case 3 -> new S3(i, 3);
            case 4 -> new S4(i, 3); case 5 -> new S5(i, 3); case 6 -> new S6(i, 3); default -> new S7(i, 3);
        };
    }
    /** mix: "1" "2" "3" "4" "8" = 그 수의 타입을 고르게 섞음(무작위 순서, 고정 시드), "3d" = 첫 타입 95%·나머지 둘 2.5%씩 */
    static Shape[] shapes(String mix) {
        Shape[] s = new Shape[1024];
        SplittableRandom r = new SplittableRandom(7);
        for (int i = 0; i < s.length; i++) {
            int t;
            if (mix.equals("3d")) { int x = r.nextInt(1000); t = x < 950 ? 0 : x < 975 ? 1 : 2; }
            else t = r.nextInt(Integer.parseInt(mix));
            s[i] = make(t, i);
        }
        return s;
    }
    static long sum(Shape[] s) { long t = 0; for (Shape x : s) t += x.area(); return t; }   // 측정 대상인 호출 지점은 여기 하나

    static void shapeChild(String mix, boolean pollute) {
        Shape[] s = shapes(mix);
        long acc = 0;
        if (pollute) { Shape[] m = shapes("4"); for (int r = 0; r < 20_000; r++) acc += sum(m); }   // 시작 때 네 타입으로 데움
        for (int r = 0; r < 20_000; r++) acc += sum(s);
        long best = Long.MAX_VALUE;
        for (int k = 0; k < 7; k++) {
            long t0 = System.nanoTime();
            for (int r = 0; r < 2_000; r++) acc += sum(s);
            best = Math.min(best, System.nanoTime() - t0);
        }
        sink = acc;
        System.out.printf("RESULT %.2f%n", best / (2_000.0 * s.length));
    }
    static void callSites() throws Exception {
        System.out.println("① 호출 지점 x.area()에 오는 타입 수와 속도 — 1,024개 배열, 무작위 순서 (ns/호출)");
        for (String mix : new String[] { "1", "2", "3", "4", "8", "3d" }) {
            String why = run(DIAG, "-XX:+PrintInlining", "Deopt", "shape", mix).stream()
                    .filter(l -> l.contains("::area") && !l.contains("Deopt$Shape::area (0 bytes)"))
                    .map(l -> l.trim().replaceAll("\\s+", " ").replaceAll("^@ \\d+ ", "")).distinct().limit(3).toList().toString();
            String name = mix.equals("3d") ? "3타입, 한 타입이 95%" : mix + "타입 고르게";
            System.out.printf("   %-18s %6s ns · %s%n", name, result("Deopt", "shape", mix), why);
        }
    }

    // =============== ② 프로파일 오염 ===============
    static void pollution() throws Exception {
        System.out.println("\n② 프로파일 오염 — 같은 sum()을 시작 때 네 타입으로 데운 뒤, 한 타입 배열만 넣음 (ns/호출)");
        System.out.printf("   처음부터 한 타입만 %s · 네 타입으로 데운 뒤 한 타입 %s%n", result("Deopt", "shape", "1"), result("Deopt", "shape", "1", "pollute"));
    }

    // =============== ③ 탈최적화 타임라인 ===============
    static abstract class Animal { abstract int sound(int x); }
    static final class Dog extends Animal { int sound(int x) { return x * 3; } }
    static final class Cat extends Animal { int sound(int x) { return x + 7; } }
    static final class Cow extends Animal { int sound(int x) { return x ^ 5; } }
    static long chorus(Animal[] a) { long t = 0; for (int i = 0; i < a.length; i++) t += a[i].sound(i); return t; }

    static void timelineChild() throws Exception {
        Animal[] a = new Animal[1024];
        Arrays.setAll(a, i -> new Dog());
        long acc = 0;
        for (int b = 0; b < 60; b++) {
            if (b == 20) { log("[Cat 클래스 로드만 함]"); Class.forName("Deopt$Cat"); }
            if (b == 35) { log("[배열 절반을 Cat으로]"); for (int i = 0; i < a.length; i += 2) a[i] = new Cat(); }
            if (b == 50) { log("[셋째 타입 Cow 추가]"); for (int i = 0; i < a.length; i += 3) a[i] = new Cow(); }
            long t0 = System.nanoTime();
            for (int r = 0; r < 200; r++) acc += chorus(a);
            log(String.format("BATCH %d %.0f", b, (System.nanoTime() - t0) / 1e3));
        }
        sink = acc;
    }
    static void log(String s) { System.out.print(s + "\n"); System.out.flush(); }   // 한 번에 써서 JVM 로그와 줄이 섞이지 않게

    /** 자식의 출력에서 BATCH 줄과 그 사이의 컴파일·탈최적화 사건을 묶음별로 정리 */
    static Map<Integer, String[]> batches(List<String> out, String method) {
        Map<Integer, String[]> m = new TreeMap<>();
        Set<String> ev = new LinkedHashSet<>();
        String simple = method.substring(method.indexOf("::") + 2);
        for (String l : out) {
            if (l.startsWith("BATCH")) {
                String[] p = l.split(" ");
                m.put(Integer.parseInt(p[1]), new String[] { p[2], String.join(", ", ev) });
                ev.clear();
            } else if (l.startsWith("[") && !l.contains("[debug]")) {
                ev.add(l);
            } else if (l.contains("[deoptimization]") && l.contains(method.replace("::", "."))) {
                Matcher x = Pattern.compile("trap_bci=(\\d+) (?:osr_bci=\\d+ )?(\\S+) (\\S+)").matcher(l);
                if (x.find()) ev.add("트랩 " + x.group(2) + "@" + x.group(1) + (l.contains(" osr ") ? "(OSR)" : ""));
            } else if (l.contains(method + " ")) {
                Matcher x = Pattern.compile("^\\s*\\d+\\s+\\d+\\s+([%sbn! ]*?)\\s*([0-4])\\s+" + Pattern.quote(method) + "\\s.*?(made not entrant: (.*))?$").matcher(l);
                if (!x.find()) continue;
                String osr = x.group(1).contains("%") ? "%" : "";
                if (x.group(4) == null) ev.add(simple + " L" + x.group(2) + osr + " 컴파일");
                else if (!x.group(4).contains("OSR invalidation")) ev.add(simple + " L" + x.group(2) + osr + " 버림(" + switch (x.group(4).trim()) {
                    case "marked for deoptimization" -> "의존성 깨짐"; case "uncommon trap" -> "트랩"; case "not used" -> "안 쓰임"; default -> x.group(4).trim(); } + ")");
            }
        }
        return m;
    }
    static void timeline() throws Exception {
        System.out.println("\n③ 탈최적화 타임라인 — chorus(animals)를 200번씩 60묶음 (묶음마다 µs, 묶음당 20.48만 호출)");
        Map<Integer, String[]> m = batches(run("-XX:+PrintCompilation", "-Xlog:deoptimization=debug", "Deopt", "timeline"), "Deopt::chorus");
        m.forEach((b, v) -> {
            if (b < 3 || (b >= 18 && b <= 23) || (b >= 33 && b <= 38) || (b >= 48 && b <= 54) || b == 59 || (!v[1].isEmpty() && b > 2))
                System.out.printf("   #%02d %6s µs%s%n", b, v[0], v[1].isEmpty() || b < 3 ? "" : " ← " + v[1]);
        });
    }

    // =============== ④ 드물던 분기가 흔해지면 (unstable_if) ===============
    static long scan(int[] a, int limit) {
        long s = 0;
        for (int v : a) { if (v > limit) s += slow(v); else s += v; }
        return s;
    }
    static long slow(int v) { return Long.numberOfTrailingZeros(v) * 31L + v % 7; }
    static void unstableChild() throws Exception {
        int[] a = new int[4096];
        Arrays.setAll(a, i -> i);
        long acc = 0;
        for (int b = 0; b < 30; b++) {
            int limit = b < 15 ? Integer.MAX_VALUE : 4000;   // 15묶음부터 1%쯤이 v > limit
            if (b == 15) log("[limit을 4000으로: 이제 가끔 v > limit]");
            long t0 = System.nanoTime();
            for (int r = 0; r < 100; r++) acc += scan(a, limit);
            log(String.format("BATCH %d %.0f", b, (System.nanoTime() - t0) / 1e3));
        }
        sink = acc;
    }
    static void unstableIf() throws Exception {
        System.out.println("\n④ 한 번도 안 가던 분기를 가기 시작 — scan(배열, limit)을 100번씩 묶음 (µs, 묶음당 40.96만 원소)");
        Map<Integer, String[]> m = batches(run("-XX:+PrintCompilation", "-Xlog:deoptimization=debug", "Deopt", "unstable"), "Deopt::scan");
        m.forEach((b, v) -> {
            if (b >= 12 || (!v[1].isEmpty() && b > 2)) System.out.printf("   #%02d %6s µs%s%n", b, v[0], v[1].isEmpty() ? "" : " ← " + v[1]);
        });
    }

    // =============== ⑤ 뜨거운 예외 — 스택 트레이스가 사라짐 ===============
    static int div(int a, int b) { return a / b; }
    static int len(String s) { return s.length(); }
    static void throwChild(String kind) {
        RuntimeException last = null;
        int firstEmpty = -1;
        String nul = null;
        for (int i = 0; i < 200_000; i++) {
            try { if (kind.equals("div")) div(i, 0); else len(nul); }
            catch (RuntimeException e) { last = e; if (firstEmpty < 0 && e.getStackTrace().length == 0) firstEmpty = i; }
        }
        System.out.printf("RESULT 처음 비어진 회차 %s · 마지막 예외: 메시지=%s, 스택 %d줄%n", firstEmpty < 0 ? "없음" : String.format("%,d", firstEmpty), last.getMessage(), last.getStackTrace().length);
    }
    static void fastThrow() throws Exception {
        System.out.println("\n⑤ 같은 자리에서 예외를 20만 번 던지고 잡음");
        for (String k : new String[] { "div", "npe" }) {
            String name = k.equals("div") ? "0으로 나누기(ArithmeticException)" : "null.length() (NullPointerException)";
            System.out.printf("   %s%n     기본: %s%n     -XX:-OmitStackTraceInFastThrow: %s%n", name, result("Deopt", "throw", k), result("-XX:-OmitStackTraceInFastThrow", "Deopt", "throw", k));
        }
    }

    // =============== ⑥ OSR ===============
    static final int CHUNK = 1 << 22;
    static void osrChild() {
        long[] stamps = new long[17];
        int k = 0;
        long s = 0;
        stamps[k++] = System.nanoTime();
        for (int i = 1; i <= 16 * CHUNK; i++) {           // main에서 한 번만 도는 긴 반복문
            s += (i ^ (s >>> 7)) * 31;
            if ((i & (CHUNK - 1)) == 0) stamps[k++] = System.nanoTime();
        }
        sink = s;
        StringBuilder sb = new StringBuilder("RESULT");
        for (int j = 1; j < k; j++) sb.append(String.format(" %.1f", (stamps[j] - stamps[j - 1]) / 1e6));
        System.out.println(sb);
    }
    static long loop(int n) { long s = 0; for (int i = 1; i <= n; i++) s += (i ^ (s >>> 7)) * 31; return s; }
    static void osrTotalChild() {
        long t0 = System.nanoTime();
        long s = 0;
        for (int i = 1; i <= 16 * CHUNK; i++) s += (i ^ (s >>> 7)) * 31;
        double once = (System.nanoTime() - t0) / 1e6;
        long acc = s;
        for (int r = 0; r < 200; r++) acc += loop(100_000);                  // 메서드로 데워서 일반 컴파일
        long t1 = System.nanoTime();
        acc += loop(16 * CHUNK);
        double normal = (System.nanoTime() - t1) / 1e6;
        sink = acc;
        System.out.printf("RESULT %.0f %.0f%n", once, normal);
    }
    static void osr() throws Exception {
        System.out.println("\n⑥ OSR — main에서 한 번만 도는 6,710만 번 반복문을 419만 번씩 끊어 잰 시간 (ms)");
        System.out.println("   기본:                      " + result("Deopt", "osr"));
        System.out.println("   -XX:-UseOnStackReplacement: " + result("-XX:-UseOnStackReplacement", "Deopt", "osr"));
        System.out.println("   -XX:TieredStopAtLevel=1:    " + result("-XX:TieredStopAtLevel=1", "Deopt", "osr"));
        List<String> pc = run("-XX:+PrintCompilation", "Deopt", "osr");
        pc.stream().filter(l -> l.contains("Deopt::osrChild")).map(l -> "     " + l.replaceAll("\\s+", " ").trim()).forEach(System.out::println);
        String[] t = result("Deopt", "osrTotal").split(" ");
        System.out.printf("   같은 반복문 전체: main에서 한 번(OSR) %s ms · 메서드로 데운 뒤 일반 컴파일 코드 %s ms%n", t[0], t[1]);
    }
}

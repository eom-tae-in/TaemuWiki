import java.lang.invoke.*;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import java.util.function.*;
import java.util.logging.*;
import java.util.regex.Pattern;

/**
 * 17-11 자바 성능 안티패턴 — 흔한 실수와 고친 모양을 경우마다 새 JVM에서 데운 뒤 재요(시간 + 연산당 할당 바이트).
 *   javac -d out AntiPatterns.java && java -Dstdout.encoding=UTF-8 -cp out AntiPatterns
 */
public class AntiPatterns {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static String child(String id) throws Exception {
        Process p = new ProcessBuilder(java(), "-Dstdout.encoding=UTF-8", "-Xmx1g", "-cp", System.getProperty("java.class.path"), "AntiPatterns", id).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), "UTF-8");
        p.waitFor();
        return out.lines().filter(l -> l.startsWith("RESULT")).findFirst().map(l -> l.substring(7)).orElse(out.trim());
    }
    static volatile long sink;
    static final com.sun.management.ThreadMXBean TM = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    /** op 한 번의 시간(가장 좋은 회차)과 할당 바이트 */
    static String measure(LongSupplier op, int perRound, String unit, double scale) {
        long acc = 0;
        long warmEnd = System.nanoTime() + 1_500_000_000L;
        while (System.nanoTime() < warmEnd) for (int i = 0; i < perRound; i++) acc += op.getAsLong();
        long best = Long.MAX_VALUE, bytes = 0;
        for (int r = 0; r < 7; r++) {
            long b0 = TM.getCurrentThreadAllocatedBytes(), t = System.nanoTime();
            for (int i = 0; i < perRound; i++) acc += op.getAsLong();
            long el = System.nanoTime() - t;
            if (el < best) { best = el; bytes = TM.getCurrentThreadAllocatedBytes() - b0; }
        }
        sink = acc;
        return String.format(unit.equals("ms") ? "%.3f %s · %,.0f B" : "%.2f %s · %,.0f B", best / (double) perRound / scale, unit, bytes / (double) perRound);
    }

    record Case(String group, String name, Supplier<String> run) {}
    static final Map<String, Case> CASES = new LinkedHashMap<>();
    static void add(String id, String group, String name, Supplier<String> run) { CASES.put(id, new Case(group, name, run)); }

    public static void main(String[] a) throws Exception {
        define();
        if (a.length > 0) { System.out.println("RESULT " + CASES.get(a[0]).run().get()); return; }
        String last = "";
        for (var e : CASES.entrySet()) {
            if (!e.getValue().group().equals(last)) { System.out.println((last.isEmpty() ? "" : "\n") + e.getValue().group()); last = e.getValue().group(); }
            System.out.printf("   %-44s %s%n", e.getValue().name(), child(e.getKey()));
        }
    }

    // ---------------- 재료 ----------------
    static final String[] INPUTS = new String[1024];
    static {
        for (int i = 0; i < INPUTS.length; i++) INPUTS[i] = i % 2 == 0 ? Integer.toString(i * 7) : "x" + i;   // 절반은 숫자가 아님
    }
    static int idx;
    static String nextInput() { return INPUTS[idx++ & 1023]; }
    static int parseOrMinus1(String s) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; } }
    static int deep(int d, String s) { return d == 0 ? parseOrMinus1(s) : deep(d - 1, s) + 0; }
    static boolean digits(String s) { if (s.isEmpty() || s.length() > 9) return false; for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') return false; return true; }
    static int checked(String s) { return digits(s) ? Integer.parseInt(s) : -1; }
    static final class Stackless extends RuntimeException { Stackless() { super(null, null, false, false); } }
    static int deepStackless(int d, String s) {
        if (d == 0) { try { if (!digits(s)) throw new Stackless(); return Integer.parseInt(s); } catch (Stackless e) { return -1; } }
        return deepStackless(d - 1, s) + 0;
    }

    static final Logger LOG = Logger.getLogger("anti");
    static { LOG.setLevel(Level.INFO); }
    record Cart(String user, List<Integer> items) {}
    static final Cart CART = new Cart("kim", List.of(1, 2, 3, 4, 5, 6, 7, 8));

    static abstract class Base { }
    public static class Svc extends Base { public int price(int q) { return q * 1200; } }
    static final Svc SVC = new Svc();
    static final Method CACHED;
    static final MethodHandle MH;
    static {
        try {
            CACHED = Svc.class.getMethod("price", int.class);
            MH = MethodHandles.lookup().findVirtual(Svc.class, "price", MethodType.methodType(int.class, int.class));
        } catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }

    static void define() {
        // ---------- ① 예외를 흐름 제어에 ----------
        String g1 = "① 예외를 흐름 제어에 — 입력의 절반이 숫자가 아닌 문자열을 int로 (ns/건 · 할당)";
        add("ex-catch", g1, "parseInt + catch (호출 깊이 5)", () -> measure(() -> deep(5, nextInput()), 100_000, "ns", 1));
        add("ex-catch-deep", g1, "parseInt + catch (호출 깊이 100)", () -> measure(() -> deep(100, nextInput()), 20_000, "ns", 1));
        add("ex-stackless", g1, "스택 트레이스 없는 예외 (깊이 100)", () -> measure(() -> deepStackless(100, nextInput()), 20_000, "ns", 1));
        add("ex-check", g1, "먼저 검사하고 parseInt (깊이 100)", () -> measure(() -> { int d = 100; return deepChecked(d, nextInput()); }, 20_000, "ns", 1));

        // ---------- ② 박싱 ----------
        String g2 = "② 박싱 — 100만 개 합·세기 (ms/회 · 할당)";
        add("box-long", g2, "Long sum += i (래퍼 누적)", () -> measure(() -> { Long s = 0L; for (int i = 0; i < 1_000_000; i++) s += i; return s; }, 10, "ms", 1e6));
        add("prim-long", g2, "long sum += i", () -> measure(() -> { long s = 0; for (int i = 0; i < 1_000_000; i++) s += i; return s; }, 10, "ms", 1e6));
        List<Integer> boxed = new ArrayList<>();
        int[] prim = new int[1_000_000];
        for (int i = 0; i < 1_000_000; i++) { boxed.add(i); prim[i] = i; }
        add("box-list", g2, "List<Integer> 100만 개의 합", () -> measure(() -> { long s = 0; for (int v : boxed) s += v; return s; }, 10, "ms", 1e6));
        add("prim-arr", g2, "int[] 100만 개의 합", () -> measure(() -> { long s = 0; for (int v : prim) s += v; return s; }, 10, "ms", 1e6));
        add("box-fill", g2, "new ArrayList<Integer>()에 100만 개 담기", () -> measure(() -> { List<Integer> l = new ArrayList<>(); for (int i = 0; i < 1_000_000; i++) l.add(i); return l.size(); }, 5, "ms", 1e6));
        add("prim-fill", g2, "new int[100만]에 담기", () -> measure(() -> { int[] l = new int[1_000_000]; for (int i = 0; i < 1_000_000; i++) l[i] = i; return l[999]; }, 5, "ms", 1e6));
        int[] keys = new int[1_000_000];
        for (int i = 0; i < keys.length; i++) keys[i] = (int) ((i * 7919L) % 1000);
        add("box-map", g2, "Map<Integer,Integer>.merge로 세기(키 1,000종)", () -> measure(() -> { Map<Integer, Integer> m = new HashMap<>(); for (int k : keys) m.merge(k, 1, Integer::sum); return m.size(); }, 5, "ms", 1e6));
        add("prim-array", g2, "int[1000] 배열로 세기", () -> measure(() -> { int[] c = new int[1000]; for (int k : keys) c[k]++; return c[7]; }, 5, "ms", 1e6));

        // ---------- ③ 반복문 안의 문자열 += ----------
        String g3 = "③ 반복문 안의 문자열 += — 조각 n개 이어 붙이기 (ms/회 · 할당)";
        for (int n : new int[] { 1_000, 10_000 }) {
            add("str-plus-" + n, g3, "s += 조각  (n=" + String.format("%,d", n) + ")", () -> measure(() -> { String s = ""; for (int i = 0; i < n; i++) s += "item" + i + ","; return s.length(); }, n >= 10_000 ? 2 : 20, "ms", 1e6));
            add("str-sb-" + n, g3, "StringBuilder (n=" + String.format("%,d", n) + ")", () -> measure(() -> { StringBuilder sb = new StringBuilder(); for (int i = 0; i < n; i++) sb.append("item").append(i).append(','); return sb.length(); }, 20, "ms", 1e6));
        }

        // ---------- ④ 맞지 않는 자료구조 ----------
        String g4 = "④ 맞지 않는 자료구조 (ms/회 · 할당)";
        List<Integer> ll = new LinkedList<>(), al = new ArrayList<>();
        for (int i = 0; i < 20_000; i++) { ll.add(i); al.add(i); }
        add("ds-linked-get", g4, "LinkedList를 get(i)로 훑기 (2만 개)", () -> measure(() -> { long s = 0; for (int i = 0; i < ll.size(); i++) s += ll.get(i); return s; }, 2, "ms", 1e6));
        add("ds-array-get", g4, "ArrayList를 get(i)로 훑기 (2만 개)", () -> measure(() -> { long s = 0; for (int i = 0; i < al.size(); i++) s += al.get(i); return s; }, 200, "ms", 1e6));
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 10_000; i++) names.add("user" + i);
        Set<String> nameSet = new HashSet<>(names);
        add("ds-list-contains", g4, "List.contains로 1만 번 찾기 (1만 개 중)", () -> measure(() -> { int c = 0; for (int i = 0; i < 10_000; i++) if (names.contains("user" + (i * 3))) c++; return c; }, 2, "ms", 1e6));
        add("ds-set-contains", g4, "HashSet.contains로 1만 번 찾기", () -> measure(() -> { int c = 0; for (int i = 0; i < 10_000; i++) if (nameSet.contains("user" + (i * 3))) c++; return c; }, 50, "ms", 1e6));
        add("ds-remove0", g4, "ArrayList.remove(0)로 큐 비우기 (10만 개)", () -> measure(() -> { List<Integer> q = new ArrayList<>(al.subList(0, 20_000)); for (int r = 0; r < 4; r++) q.addAll(al.subList(0, 20_000)); long s = 0; while (!q.isEmpty()) s += q.remove(0); return s; }, 2, "ms", 1e6));
        add("ds-deque", g4, "ArrayDeque.poll로 큐 비우기 (10만 개)", () -> measure(() -> { ArrayDeque<Integer> q = new ArrayDeque<>(al.subList(0, 20_000)); for (int r = 0; r < 4; r++) q.addAll(al.subList(0, 20_000)); long s = 0; while (!q.isEmpty()) s += q.poll(); return s; }, 50, "ms", 1e6));

        // ---------- ⑤ 정규식 ----------
        String g5 = "⑤ 정규식을 매번 컴파일 (ns/건 · 할당)";
        String[] lines = new String[256];
        for (int i = 0; i < lines.length; i++) lines[i] = "order" + i + " , qty" + (i % 9) + " , " + (i * 13);
        Pattern P = Pattern.compile("[a-z]+\\d+");
        Pattern SEP = Pattern.compile("\\s*,\\s*");
        add("re-matches", g5, "String.matches(\"[a-z]+\\\\d+\")", () -> measure(() -> lines[idx++ & 255].substring(0, 6).matches("[a-z]+\\d+") ? 1 : 0, 50_000, "ns", 1));
        add("re-pattern", g5, "미리 컴파일한 Pattern.matcher().matches()", () -> measure(() -> P.matcher(lines[idx++ & 255].substring(0, 6)).matches() ? 1 : 0, 50_000, "ns", 1));
        add("re-split-regex", g5, "split(\"\\\\s*,\\\\s*\") (정규식)", () -> measure(() -> lines[idx++ & 255].split("\\s*,\\s*").length, 50_000, "ns", 1));
        add("re-split-pattern", g5, "미리 컴파일한 Pattern.split", () -> measure(() -> SEP.split(lines[idx++ & 255]).length, 50_000, "ns", 1));
        add("re-split-char", g5, "split(\",\") (한 글자는 정규식 안 씀)", () -> measure(() -> lines[idx++ & 255].split(",").length, 50_000, "ns", 1));

        // ---------- ⑥ 꺼진 로그의 메시지 만들기 ----------
        String g6 = "⑥ 꺼진 디버그 로그(FINE, 레벨은 INFO) (ns/건 · 할당)";
        add("log-concat", g6, "LOG.fine(\"user=\" + user + \" cart=\" + cart)", () -> measure(() -> { LOG.fine("user=" + CART.user() + " cart=" + CART); return 1; }, 100_000, "ns", 1));
        add("log-supplier", g6, "LOG.fine(() -> \"user=\" + …) (Supplier)", () -> measure(() -> { LOG.fine(() -> "user=" + CART.user() + " cart=" + CART); return 1; }, 100_000, "ns", 1));
        add("log-guard", g6, "if (LOG.isLoggable(FINE)) …", () -> measure(() -> { if (LOG.isLoggable(Level.FINE)) LOG.fine("user=" + CART.user() + " cart=" + CART); return 1; }, 100_000, "ns", 1));

        // ---------- ⑦ 공유 카운터 경합 ----------
        String g7 = "⑦ 스레드 2개가 공유 카운터를 1천만 번씩 올리기 (ms/회)";
        add("cnt-sync", g7, "synchronized 메서드", () -> contend(n -> { for (int i = 0; i < n; i++) syncInc(); }));
        add("cnt-lock", g7, "ReentrantLock", () -> contend(n -> { for (int i = 0; i < n; i++) { L.lock(); try { plain++; } finally { L.unlock(); } } }));
        add("cnt-atomic", g7, "AtomicLong.incrementAndGet", () -> contend(n -> { for (int i = 0; i < n; i++) ATOMIC.incrementAndGet(); }));
        add("cnt-adder", g7, "LongAdder.increment", () -> contend(n -> { for (int i = 0; i < n; i++) ADDER.increment(); }));
        add("cnt-local", g7, "각자 세고 마지막에 한 번만 더하기", () -> contend(n -> { long c = 0; for (int i = 0; i < n; i++) c++; ATOMIC.addAndGet(c); }));

        // ---------- ⑧ 리플렉션 ----------
        String g8 = "⑧ 리플렉션으로 메서드 부르기 (ns/건 · 할당)";
        add("ref-lookup", g8, "매번 getMethod + invoke", () -> measure(() -> { try { return (int) Svc.class.getMethod("price", int.class).invoke(SVC, idx++ & 7); } catch (Exception e) { throw new RuntimeException(e); } }, 50_000, "ns", 1));
        add("ref-cached", g8, "Method를 저장해 두고 invoke", () -> measure(() -> { try { return (int) CACHED.invoke(SVC, idx++ & 7); } catch (Exception e) { throw new RuntimeException(e); } }, 200_000, "ns", 1));
        add("ref-mh", g8, "static final MethodHandle.invokeExact", () -> measure(() -> { try { return (int) MH.invokeExact(SVC, idx++ & 7); } catch (Throwable e) { throw new RuntimeException(e); } }, 200_000, "ns", 1));
        add("ref-direct", g8, "그냥 호출", () -> measure(() -> SVC.price(idx++ & 7), 200_000, "ns", 1));

        // ---------- ⑨ 포매터를 매번 만들기 ----------
        String g9 = "⑨ 날짜 포매터를 매번 만들기 (ns/건 · 할당)";
        Date d = new Date(1_790_000_000_000L);
        LocalDateTime ldt = LocalDateTime.ofInstant(d.toInstant(), ZoneOffset.UTC);
        DateTimeFormatter F = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        add("fmt-new-sdf", g9, "new SimpleDateFormat(…).format", () -> measure(() -> new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(d).length(), 50_000, "ns", 1));
        add("fmt-dtf-new", g9, "DateTimeFormatter.ofPattern(…).format (매번)", () -> measure(() -> DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(ldt).length(), 50_000, "ns", 1));
        add("fmt-dtf-const", g9, "static final DateTimeFormatter.format", () -> measure(() -> F.format(ldt).length(), 50_000, "ns", 1));
    }
    static int deepChecked(int d, String s) { return d == 0 ? checked(s) : deepChecked(d - 1, s) + 0; }

    static long plain;
    static final ReentrantLock L = new ReentrantLock();
    static final AtomicLong ATOMIC = new AtomicLong();
    static final LongAdder ADDER = new LongAdder();
    static synchronized void syncInc() { plain++; }
    static String contend(IntConsumer body) {
        int n = 10_000_000;
        for (int w = 0; w < 3; w++) run2(body, n / 10);
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 5; r++) best = Math.min(best, run2(body, n));
        return String.format("%.1f ms", best / 1e6);
    }
    static long run2(IntConsumer body, int n) {
        Thread a = new Thread(() -> body.accept(n)), b = new Thread(() -> body.accept(n));
        long t = System.nanoTime();
        a.start(); b.start();
        try { a.join(); b.join(); } catch (InterruptedException e) { }
        return System.nanoTime() - t;
    }
}

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.Opcode;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 27-04 Java 6·7 — ① 6: 컴파일러 API·ServiceLoader·NavigableMap·Deque, ② 7: try-with-resources와 가려진 예외,
 * ③ 문자열 switch의 바이트코드, ④ NIO.2 Files vs File, ⑤ Fork/Join 작업 훔치기. 파일은 work/에만 두고 지워요.
 */
public class Java67Lab {
    static final Path W = Path.of("work");

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            javaSix();
            tryWithResources();
            stringSwitch();
            nio2();
            forkJoin();
        } finally {
            clean();
        }
    }

    // ---------- ① Java 6 ----------

    static void javaSix() throws Exception {
        System.out.println("① Java 6(2006) — 실행 중 컴파일·서비스 찾기·탐색 가능한 컬렉션");
        javax.tools.JavaCompiler jc = javax.tools.ToolProvider.getSystemJavaCompiler();
        Path src = W.resolve("Hello.java");
        Files.writeString(src, "public class Hello { public static String hi() { return \"컴파일러 API로 만든 클래스\"; } }");
        int rc = jc.run(null, null, null, "-d", W.toString(), src.toString());
        try (var loader = new java.net.URLClassLoader(new java.net.URL[] {W.toUri().toURL()})) {
            Object r = loader.loadClass("Hello").getMethod("hi").invoke(null);
            System.out.println("  javax.tools(JSR 199): 반환 코드 " + rc + " → " + r);
        }
        List<String> drivers = new ArrayList<>();
        java.util.ServiceLoader.load(java.sql.Driver.class).forEach(d -> drivers.add(d.getClass().getName()));
        System.out.println("  ServiceLoader(Java 6 공개 API): JDBC 드라이버 " + drivers.size() + "개(클래스 경로에 넣으면 Class.forName 없이 자동 등록, JDBC 4.0)");
        TreeMap<Integer, String> grades = new TreeMap<>(Map.of(60, "D", 70, "C", 80, "B", 90, "A"));
        System.out.println("  NavigableMap: floorEntry(85) = " + grades.floorEntry(85) + ", headMap(80) = " + grades.headMap(80)
                + ", descendingMap = " + grades.descendingMap());
        ArrayDeque<String> dq = new ArrayDeque<>();
        dq.push("a");
        dq.addLast("z");
        dq.push("b");
        System.out.println("  ArrayDeque: push a, addLast z, push b → " + dq + " | TreeSet.ceiling(75) = " + new TreeSet<>(grades.keySet()).ceiling(75)
                + " | System.console() = " + System.console());
        System.out.println();
    }

    // ---------- ② Java 7: try-with-resources ----------

    static final class Res implements AutoCloseable {
        final String name;
        final List<String> log;
        Res(String name, List<String> log) { this.name = name; this.log = log; log.add("open " + name); }
        @Override public void close() {
            log.add("close " + name);
            throw new IllegalStateException(name + " 닫기 실패");
        }
    }

    static void tryWithResources() {
        System.out.println("② Java 7 try-with-resources — 본문도 실패하고 닫기도 실패하면");
        List<String> log = new ArrayList<>();
        String old;
        Res r = null;
        try {
            try {
                r = new Res("a", log);
                throw new RuntimeException("본문 실패");
            } finally {
                if (r != null) r.close();                        // 옛 방식: finally의 예외가 본문 예외를 덮어씀
            }
        } catch (RuntimeException e) {
            old = e.getMessage() + " (가려진 예외 " + e.getSuppressed().length + "개)";
        }
        System.out.println("  옛 try-finally → 잡힌 예외: " + old + " — '본문 실패'는 사라짐");
        log.clear();
        String twr;
        try (Res a = new Res("a", log); Res b = new Res("b", log)) {
            log.add("본문");
            throw new RuntimeException("본문 실패");
        } catch (RuntimeException e) {
            List<String> sup = new ArrayList<>();
            for (Throwable s : e.getSuppressed()) sup.add(s.getMessage());
            twr = e.getMessage() + ", 가려진 예외 " + sup;
        }
        System.out.println("  try-with-resources → 순서 " + log + " | 잡힌 예외: " + twr);
        System.out.println("  같은 해 Project Coin: 다이아몬드 " + new TreeMap<String, List<Integer>>().getClass().getSimpleName()
                + "<>, 이진 리터럴 0b1010 = " + 0b1010 + ", 밑줄 1_000_000 = " + 1_000_000 + ", 다중 catch, 정밀한 재던지기");
        System.out.println();
    }

    // ---------- ③ 문자열 switch ----------

    static void stringSwitch() throws IOException {
        System.out.println("③ Java 7 문자열 switch — 컴파일러가 hashCode로 먼저 고르고 equals로 확인해요");
        Path src = W.resolve("Sw.java");
        Files.writeString(src, """
                public class Sw {
                    static int f(String s) {
                        switch (s) {
                            case "Aa": return 1;
                            case "BB": return 2;     // "Aa"와 hashCode가 같아요(2112)
                            case "kim": return 3;
                            default: return 0;
                        }
                    }
                }
                """);
        Path out = W.resolve("sw");
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), "--release", "8", "-d", out.toString(), src.toString());
        if (rc != 0) throw new IllegalStateException(err.toString());
        ClassModel cm = ClassFile.of().parse(Files.readAllBytes(out.resolve("Sw.class")));
        List<String> calls = new ArrayList<>();
        int switches = 0;
        for (var m : cm.methods()) {
            if (!m.methodName().equalsString("f")) continue;
            for (var e : m.code().orElseThrow()) {
                if (e instanceof Instruction i) {
                    if (i.opcode() == Opcode.LOOKUPSWITCH || i.opcode() == Opcode.TABLESWITCH) switches++;
                    if (e instanceof java.lang.classfile.instruction.InvokeInstruction inv) calls.add(inv.name().stringValue());
                }
            }
        }
        System.out.println("  \"Aa\".hashCode() = " + "Aa".hashCode() + ", \"BB\".hashCode() = " + "BB".hashCode() + " | f의 바이트코드: switch 명령 " + switches + "개, 호출 " + calls);
        System.out.println();
    }

    // ---------- ④ NIO.2 ----------

    static void nio2() throws IOException {
        System.out.println("④ Java 7 NIO.2(java.nio.file) — 실패의 이유를 알려 줘요");
        boolean deleted = new File(W.resolve("missing-old.txt").toString()).delete();
        String why;
        try {
            Files.delete(W.resolve("nofile.txt"));
            why = "지움";
        } catch (NoSuchFileException e) {
            why = "NoSuchFileException: " + W.relativize(Path.of(e.getFile())) ;
        }
        System.out.println("  옛 File.delete() → " + deleted + "(이유 없음) | Files.delete() → " + why);
        Path dir = Files.createDirectories(W.resolve("tree/a/b"));
        Files.writeString(dir.resolve("x.txt"), "1");
        Files.writeString(W.resolve("tree/y.txt"), "22");
        try (Stream<Path> s = Files.walk(W.resolve("tree"))) {
            System.out.println("  Files.walk로 본 파일 " + s.filter(Files::isRegularFile).map(p -> W.resolve("tree").relativize(p).toString()).sorted().toList()
                    + " | 크기 합계 " + Files.size(dir.resolve("x.txt")) + "+" + Files.size(W.resolve("tree/y.txt")) + "바이트");
        }
        System.out.println();
    }

    // ---------- ⑤ Fork/Join ----------

    static final class Sum extends RecursiveTask<Long> {
        final long[] a;
        final int lo, hi;
        Sum(long[] a, int lo, int hi) { this.a = a; this.lo = lo; this.hi = hi; }
        @Override protected Long compute() {
            if (hi - lo <= 100_000) {
                long s = 0;
                for (int i = lo; i < hi; i++) s += a[i] % 7;
                return s;
            }
            int mid = (lo + hi) >>> 1;
            Sum left = new Sum(a, lo, mid);
            left.fork();                                          // 왼쪽은 다른 작업자가 훔쳐 갈 수 있게
            return new Sum(a, mid, hi).compute() + left.join();
        }
    }

    static void forkJoin() {
        System.out.println("⑤ Java 7 Fork/Join(JSR 166y) — 나눠서 합치기, 남는 작업자가 일을 훔쳐요(CPU " + Runtime.getRuntime().availableProcessors() + "개)");
        long[] a = new long[20_000_000];
        for (int i = 0; i < a.length; i++) a[i] = i;
        long bestSeq = Long.MAX_VALUE, bestFj = Long.MAX_VALUE, steals = 0, s1 = 0, s2 = 0;
        try (ForkJoinPool pool = new ForkJoinPool(2)) {
            for (int r = 0; r < 5; r++) {
                long t0 = System.nanoTime();
                s1 = 0;
                for (long x : a) s1 += x % 7;
                bestSeq = Math.min(bestSeq, System.nanoTime() - t0);
                t0 = System.nanoTime();
                s2 = pool.invoke(new Sum(a, 0, a.length));
                bestFj = Math.min(bestFj, System.nanoTime() - t0);
            }
            steals = pool.getStealCount();
        }
        System.out.printf("  순차 %.1f ms vs Fork/Join(작업자 2) %.1f ms | 결과 같음? %s | 훔친 작업 수 %s%n",
                bestSeq / 1e6, bestFj / 1e6, s1 == s2, steals > 0 ? "0보다 큼" : "0");
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

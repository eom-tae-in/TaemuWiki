import java.lang.management.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;

/**
 * 15-11 런타임 데이터 영역 — 메모리 풀 목록, PC(바이트코드 위치), 스레드마다의 스택, static 값의 자리,
 * 영역마다 다른 오류.
 *   javac -d out AreasDemo.java && java -Dstdout.encoding=UTF-8 -cp out AreasDemo
 */
public class AreasDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a[0]); return; }
        pools();
        pc();
        stacks();
        statics();
        errors();
    }

    // ───────────── ① JVM이 보여 주는 메모리 풀 ─────────────
    static void pools() {
        System.out.println("① MemoryPoolMXBean 목록 (G1, 기본 설정)");
        for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) {
            MemoryUsage u = p.getUsage();
            System.out.printf("   %-8s %-34s 사용 %7.1f MiB · 확보 %7.1f MiB · 최대 %s%n", p.getType() == MemoryType.HEAP ? "HEAP" : "NON_HEAP", p.getName(),
                    u.getUsed() / 1048576.0, u.getCommitted() / 1048576.0, u.getMax() < 0 ? "제한 없음" : String.format("%.0f MiB", u.getMax() / 1048576.0));
        }
    }

    // ───────────── ② PC = 지금 실행 중인 바이트코드 위치 ─────────────
    static int where() {   // 나를 부른 프레임의 바이트코드 위치(bci)
        return StackWalker.getInstance().walk(s -> s.skip(1).findFirst().orElseThrow().getByteCodeIndex());
    }
    static void pc() {
        System.out.println("② 프레임마다의 '지금 위치'(bci) — StackWalker.StackFrame.getByteCodeIndex()");
        int x = where();
        int y = where() + 0;
        int z = 0;
        for (int i = 0; i < 2; i++) z += where();
        System.out.println("   첫 호출 bci=" + x + " · 둘째 호출 bci=" + y + " · 반복문 안 호출 bci 합=" + z + " (같은 위치를 두 번)");
        StackWalker.getInstance().forEach(f -> System.out.println("   스택: " + f.getMethodName() + " @bci " + f.getByteCodeIndex() + " (줄 " + f.getLineNumber() + ")"));
    }

    // ───────────── ③ 스택은 스레드마다 — 예약과 확보 ─────────────
    static void stacks() throws Exception {
        System.out.println("③ 스레드 200개를 만들 때 스레드 스택 메모리 (NMT, 새 JVM)");
        for (String l : run(JAVA, "-XX:NativeMemoryTracking=summary", "-cp", System.getProperty("java.class.path"), "AreasDemo", "threads")) System.out.println("   " + l);
    }
    static String nmtThread() throws Exception {
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "jcmd").toString(), "" + ProcessHandle.current().pid(), "VM.native_memory", "summary", "scale=KB").redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes()); p.waitFor();
        String[] ls = out.split("\n");
        for (int i = 0; i < ls.length; i++) if (ls[i].contains("-                    Thread (")) {
            String head = ls[i].replaceAll("\\s+", " ").trim(), cnt = ls[i + 1].replaceAll("\\s+", " ").trim(), stack = ls[i + 2].replaceAll("\\s+", " ").trim();
            return head.replace("- Thread ", "") + " | " + cnt + " | " + stack;
        }
        return "?";
    }

    // ───────────── ④ static 필드의 값은 어디에? ─────────────
    static class Big { static byte[] DATA = new byte[64 << 20]; static int touch() { return DATA.length; } }
    static void statics() throws Exception {
        System.out.println("④ static byte[64 MiB]를 가진 클래스를 초기화하면 어느 풀이 늘까");
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        System.gc();
        long h0 = mem.getHeapMemoryUsage().getUsed(), n0 = pool("Metaspace");
        int len = Big.touch();
        System.gc();
        System.out.printf("   Big 초기화(%d MiB) → 힙 %+.1f MiB · Metaspace %+.2f MiB%n", len >> 20, (mem.getHeapMemoryUsage().getUsed() - h0) / 1048576.0, (pool("Metaspace") - n0) / 1048576.0);
        System.out.println("   Big.class의 static 필드는 힙의 Class 객체(미러) 안에, 클래스 구조는 Metaspace에");
    }
    static long pool(String name) { for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getName().equals(name)) return p.getUsage().getUsed(); return -1; }

    // ───────────── ⑤ 영역마다 다른 오류 ─────────────
    static void errors() throws Exception {
        System.out.println("⑤ 영역마다 다른 오류 (각각 새 JVM)");
        String cp = System.getProperty("java.class.path");
        String[][] cases = {
                { "JVM 스택", "stack" },
                { "힙", "heap", "-Xmx32m" },
                { "힙(배열 한도)", "array" },
                { "Metaspace", "meta", "-XX:MaxMetaspaceSize=24m" },
                { "직접 메모리", "direct", "-XX:MaxDirectMemorySize=16m" } };
        for (String[] c : cases) {
            List<String> cmd = new ArrayList<>(List.of(JAVA));
            cmd.addAll(Arrays.asList(c).subList(2, c.length));
            cmd.addAll(List.of("-cp", cp, "AreasDemo", c[1]));
            String line = run(cmd.toArray(String[]::new)).stream().filter(l -> l.startsWith("→")).findFirst().orElse("(출력 없음)");
            System.out.printf("   %-14s %s%n", c[0], line);
        }
    }

    static int depth;
    static void down() { depth++; down(); }
    static void child(String mode) throws Exception {
        try {
            switch (mode) {
                case "threads" -> {
                    String before = nmtThread();
                    List<Thread> ts = new ArrayList<>();
                    var latch = new java.util.concurrent.CountDownLatch(1);
                    for (int i = 0; i < 200; i++) { Thread t = new Thread(() -> { try { latch.await(); } catch (InterruptedException e) { } }); t.start(); ts.add(t); }
                    String after = nmtThread();
                    latch.countDown();
                    for (Thread t : ts) t.join();
                    System.out.println("전: " + before);
                    System.out.println("후: " + after);
                }
                case "stack" -> { try { down(); } catch (StackOverflowError e) { System.out.println("→ " + e + " (깊이 " + depth + ")"); } }
                case "heap" -> { List<long[]> l = new ArrayList<>(); while (true) l.add(new long[1 << 16]); }
                case "array" -> { long[] x = new long[Integer.MAX_VALUE]; System.out.println(x.length); }
                case "meta" -> {
                    byte[] b = java.lang.classfile.ClassFile.of().build(java.lang.constant.ClassDesc.of("Probe"), cb -> cb.withFlags(java.lang.reflect.AccessFlag.PUBLIC));
                    var lk = java.lang.invoke.MethodHandles.lookup(); int n = 0;
                    try { while (true) { lk.defineHiddenClass(b, false, java.lang.invoke.MethodHandles.Lookup.ClassOption.STRONG); n++; } }
                    catch (OutOfMemoryError e) {   // Metaspace가 꽉 차서 문자열 연결(indy)용 클래스도 못 만드니, 연결 없이 출력
                        System.out.print("→ "); System.out.print(e); System.out.print(" (숨은 클래스 "); System.out.print(n); System.out.println("개)"); }
                }
                case "direct" -> { List<ByteBuffer> l = new ArrayList<>(); while (true) l.add(ByteBuffer.allocateDirect(1 << 20)); }
            }
        } catch (OutOfMemoryError e) { System.out.println("→ " + e); }
    }

    static List<String> run(String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(cmd)); c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
}

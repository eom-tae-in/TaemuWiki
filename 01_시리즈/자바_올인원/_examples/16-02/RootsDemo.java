import java.lang.management.*;
import java.lang.ref.*;
import java.nio.file.*;
import java.util.*;

/**
 * 16-02 도달 가능성과 GC 루트 — 무엇이 객체를 살리나(static, 지역 변수, 스레드, 순환), JIT이 일찍 놓아 주는 지역 변수와
 * reachabilityFence, HotSpot이 실제로 훑는 루트 종류, 표시 비용은 살아 있는 객체 수에 비례.
 *   javac -d out RootsDemo.java && java -Dstdout.encoding=UTF-8 -cp out RootsDemo
 */
public class RootsDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static Object STATIC_HOLD;
    static Object sink;

    static boolean gone(WeakReference<?> w) throws InterruptedException {
        for (int i = 0; i < 3 && w.get() != null; i++) { System.gc(); Thread.sleep(20); }
        return w.get() == null;
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a[0]); return; }
        System.out.println("① 무엇이 객체를 살려 두나 — WeakReference로 관찰 (System.gc 뒤 치워졌나?)");
        Object s = new Object(); STATIC_HOLD = s; WeakReference<Object> ws = new WeakReference<>(s); s = null;
        System.out.println("   static 필드가 가리킴                 → 치워짐? " + gone(ws));
        Object local = new Object(); WeakReference<Object> wl = new WeakReference<>(local);
        System.out.println("   지금 실행 중인 메서드의 지역 변수     → 치워짐? " + gone(wl) + "  (아래에서 local을 또 씀: " + (local != null) + ")");
        Object forThread = new Object(); WeakReference<Object> wt = new WeakReference<>(forThread);
        Object[] box = { forThread }; forThread = null;
        var latch = new java.util.concurrent.CountDownLatch(1);
        Thread t = new Thread(() -> { Object mine = box[0]; box[0] = null; try { latch.await(); } catch (InterruptedException e) { } sink = mine.hashCode(); });
        t.start(); Thread.sleep(50);
        System.out.println("   살아 있는 스레드만 가리킴             → 치워짐? " + gone(wt));
        latch.countDown(); t.join();
        System.out.println("   그 스레드가 끝난 뒤                   → 치워짐? " + gone(wt));
        Object[] p = new Object[1], q = new Object[1]; p[0] = q; q[0] = p;              // 서로를 가리키는 순환
        WeakReference<Object> wc = new WeakReference<>(p); p = null; q = null;
        System.out.println("   서로만 가리키는 순환(루트에서 끊김)   → 치워짐? " + gone(wc));

        System.out.println("② 다 쓴 지역 변수 — 인터프리터 vs JIT (새 JVM, -Xmx64m)");
        for (String l : run("-Xint", "early")) System.out.println("   -Xint  " + l);
        for (String l : run(null, "early")) System.out.println("   기본   " + l);

        System.out.println("③ G1이 젊은 GC 때 훑는 '바깥 루트' 종류 (-Xlog:gc+phases=trace, 한 번의 GC)");
        Path log = Files.createTempFile("gc", ".log");
        run("-Xlog:gc+phases=trace:file=" + log, "early");
        List<String> lines = Files.readAllLines(log);
        String first = lines.stream().filter(l -> l.contains("Ext Root Scanning")).findFirst().map(l -> l.replaceAll(".*(GC\\(\\d+\\)).*", "$1")).orElse("GC(0)");
        boolean on = false;
        for (String l : lines) {
            if (!l.contains(first + " ")) continue;
            if (l.contains("Ext Root Scanning")) { on = true; continue; }
            if (on && l.contains("Scan Heap Roots")) { System.out.println("   + " + l.replaceAll(".*\\) +", "").replaceAll(" \\(ms\\).*", "") + "  ← 옛 세대→젊은 세대 참조(기억 집합, 16-05)"); break; }
            if (on) System.out.println("   - " + l.replaceAll(".*\\)   +", "").replaceAll(" \\(ms\\).*", ""));
        }

        System.out.println("④ 전체 GC 한 번의 시간 — 살아 있는 객체 수에 비례 (새 JVM, -Xmx1g, 3번 중 가운데)");
        for (String n : new String[] { "0", "1000000", "4000000" })
            for (String l : run("-Xmx1g", "live" + n)) System.out.println("   " + l);
    }

    static Object hold;
    static boolean probe(int kb) {                     // o는 만든 뒤 다시 안 씀
        Object o = new Object();
        WeakReference<Object> w = new WeakReference<>(o);
        for (int i = 0; i < kb; i++) sink = new byte[1024];
        return w.get() == null;
    }
    static boolean probeFence(int kb) {
        Object o = new Object();
        WeakReference<Object> w = new WeakReference<>(o);
        for (int i = 0; i < kb; i++) sink = new byte[1024];
        boolean g = w.get() == null;
        Reference.reachabilityFence(o);                 // 여기까지는 o가 '닿을 수 있음'으로 남게
        return g;
    }
    static final class Node { Node next; }

    static void child(String mode) throws Exception {
        if (mode.equals("early")) {
            boolean first = probe(200_000);
            for (int i = 0; i < 30_000; i++) { probe(1); probeFence(1); }
            System.out.println("다 쓴 o가 실행 도중 치워졌나? 첫 호출 " + first + " · 컴파일 뒤 " + probe(200_000) + " · reachabilityFence를 둔 쪽 " + probeFence(200_000));
        } else if (mode.startsWith("live")) {
            int n = Integer.parseInt(mode.substring(4));
            Node head = null; for (int i = 0; i < n; i++) { Node x = new Node(); x.next = head; head = x; }
            hold = head;
            List<Long> ms = new ArrayList<>();
            for (int r = 0; r < 3; r++) { long t0 = System.nanoTime(); System.gc(); ms.add((System.nanoTime() - t0) / 1_000); }
            Collections.sort(ms);
            System.out.printf("살아 있는 노드 %,9d개 → System.gc() %,7d µs · 힙 사용 %.1f MiB%n", n, ms.get(1), ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / 1048576.0);
        }
    }

    static List<String> run(String flag, String mode) throws Exception {
        List<String> c = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-Xmx64m"));
        if (flag != null) { if (flag.startsWith("-Xmx")) c.remove("-Xmx64m"); c.add(flag); }
        c.addAll(List.of("-cp", System.getProperty("java.class.path"), "RootsDemo", mode));
        Process pr = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(pr.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        pr.waitFor();
        return out;
    }
}

import java.lang.foreign.*;
import java.lang.management.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

import javax.management.*;

/**
 * 16-18 오프힙과 네이티브 메모리 — RSS가 힙보다 큰 이유를 NMT(Native Memory Tracking)로 나눠 보고,
 * 스레드 스택·다이렉트 버퍼·FFM 세그먼트·메모리 맵 파일·glibc malloc 아레나·힙 미리 만지기·힙 반납이
 * RSS에 어떻게 보이는지 재요.
 *   javac -d out OffHeap.java && java -Dstdout.encoding=UTF-8 -cp out OffHeap
 */
public class OffHeap {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(Map<String, String> env, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().putAll(env);
        Process p = pb.start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static void show(String title, List<String> lines) { System.out.println(title); lines.forEach(l -> System.out.println("   " + l)); }
    static volatile Object sink;

    static long rssMiB() {
        try { return Files.readAllLines(Path.of("/proc/self/status")).stream().filter(l -> l.startsWith("VmRSS")).mapToLong(l -> Long.parseLong(l.replaceAll("\\D", ""))).findFirst().orElse(0) >> 10; }
        catch (Exception e) { return -1; }
    }
    static String nmt(String arg) throws Exception {
        MBeanServer s = ManagementFactory.getPlatformMBeanServer();
        return (String) s.invoke(new ObjectName("com.sun.management:type=DiagnosticCommand"), "vmNativeMemory", new Object[] { new String[] { arg } }, new String[] { String[].class.getName() });
    }
    /** NMT summary에서 범주별 committed(KB) */
    static Map<String, Long> nmtCommitted() throws Exception {
        Map<String, Long> m = new LinkedHashMap<>();
        String cur = null;
        for (String l : nmt("summary").lines().toList()) {
            String t = l.trim();
            java.util.regex.Matcher h = java.util.regex.Pattern.compile("^-\\s+(.+?) \\(reserved=(\\d+)KB, committed=(\\d+)KB\\)").matcher(t);
            if (h.find()) { m.put(h.group(1), Long.parseLong(h.group(3))); continue; }
            java.util.regex.Matcher tot = java.util.regex.Pattern.compile("^Total: reserved=(\\d+)KB, committed=(\\d+)KB").matcher(t);
            if (tot.find()) m.put("Total", Long.parseLong(tot.group(2)));
        }
        return m;
    }
    static String top(Map<String, Long> m, int k) {
        StringBuilder sb = new StringBuilder();
        m.entrySet().stream().filter(e -> !e.getKey().equals("Total")).sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(k)
                .forEach(e -> sb.append(String.format("%s %.1f · ", e.getKey(), e.getValue() / 1024.0)));
        return sb.toString();
    }
    static Map<String, Long> diff(Map<String, Long> a, Map<String, Long> b) {
        Map<String, Long> d = new LinkedHashMap<>();
        for (var e : b.entrySet()) d.put(e.getKey(), e.getValue() - a.getOrDefault(e.getKey(), 0L));
        return d;
    }
    static String grown(Map<String, Long> d, int k) {
        StringBuilder sb = new StringBuilder();
        d.entrySet().stream().filter(e -> !e.getKey().equals("Total")).sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(k)
                .forEach(e -> sb.append(String.format("%s %+.1f · ", e.getKey(), e.getValue() / 1024.0)));
        return sb.toString();
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        show("① 아무것도 안 하는 JVM(-Xmx256m, G1) — RSS와 NMT 범주별 committed(MiB)", run(Map.of(), "-Xmx256m", "-XX:NativeMemoryTracking=summary", "OffHeap", "idle"));
        show("② 무엇이 늘리나 — 하나씩 하고 NMT·RSS 변화(MiB)", run(Map.of(), "-Xmx256m", "-XX:NativeMemoryTracking=summary", "--enable-native-access=ALL-UNNAMED", "OffHeap", "grow"));
        show("③ 힙의 committed와 RSS — 만지기 전과 후(-Xms1g -Xmx1g)", run(Map.of(), "-Xms1g", "-Xmx1g", "OffHeap", "touch"));
        show("   같은 설정 + -XX:+AlwaysPreTouch", run(Map.of(), "-Xms1g", "-Xmx1g", "-XX:+AlwaysPreTouch", "OffHeap", "touch"));
        show("④ 힙을 OS에 돌려주기 — 400 MiB 쓰고 버린 뒤 (G1, -Xmx1g)", run(Map.of(), "-Xmx1g", "OffHeap", "shrink"));
        show("   같은 설정 + -XX:G1PeriodicGCInterval=1000", run(Map.of(), "-Xmx1g", "-XX:G1PeriodicGCInterval=1000", "OffHeap", "shrink"));
        show("⑤ glibc malloc 아레나 — 스레드 16개가 차례로 네이티브 메모리를 잡았다 놓기", run(Map.of(), "-Xmx256m", "-XX:NativeMemoryTracking=summary", "OffHeap", "arena"));
        show("   같은 일 + MALLOC_ARENA_MAX=2", run(Map.of("MALLOC_ARENA_MAX", "2"), "-Xmx256m", "-XX:NativeMemoryTracking=summary", "OffHeap", "arena"));
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "idle" -> idle();
            case "grow" -> grow();
            case "touch" -> touch();
            case "shrink" -> shrink();
            case "arena" -> arena();
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    static void idle() throws Exception {
        Thread.sleep(300);
        Map<String, Long> m = nmtCommitted();
        MemoryUsage h = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        System.out.printf("RSS %d MiB · 힙 used %d / committed %d / max %d MiB · NMT 합계 committed %.1f MiB%n", rssMiB(), h.getUsed() >> 20, h.getCommitted() >> 20, h.getMax() >> 20,
                m.get("Total") / 1024.0);
        System.out.println("상위: " + top(m, 8));
    }

    static void grow() throws Exception {
        Map<String, Long> base = nmtCommitted();
        long rss0 = rssMiB();
        // 1) 플랫폼 스레드 200개
        CountDownLatch never = new CountDownLatch(1);
        for (int i = 0; i < 200; i++) { Thread t = new Thread(() -> { try { never.await(); } catch (InterruptedException e) {} }); t.setDaemon(true); t.start(); }
        Thread.sleep(200);
        Map<String, Long> m1 = nmtCommitted(); long rss1 = rssMiB();
        System.out.printf("스레드 200개 시작       RSS %+4d · NMT %s%n", rss1 - rss0, grown(diff(base, m1), 2));
        // 2) 가상 스레드 10,000개
        System.gc(); Thread.sleep(100);
        long h1 = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        rss1 = rssMiB(); m1 = nmtCommitted();
        for (int i = 0; i < 10_000; i++) Thread.ofVirtual().start(() -> { try { never.await(); } catch (InterruptedException e) {} });
        Thread.sleep(300);
        System.gc(); Thread.sleep(100);
        long h2 = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        Map<String, Long> m2 = nmtCommitted(); long rss2 = rssMiB();
        System.out.printf("가상 스레드 10,000개    RSS %+4d · NMT %s · 힙 used %+.1f MiB(멈춘 가상 스레드의 스택은 힙의 객체)%n", rss2 - rss1, grown(diff(m1, m2), 2), (h2 - h1) / 1048576.0);
        // 3) 다이렉트 버퍼 200 MiB
        List<ByteBuffer> direct = new ArrayList<>();
        for (int i = 0; i < 200; i++) direct.add(ByteBuffer.allocateDirect(1 << 20));
        Map<String, Long> m3 = nmtCommitted(); long rss3 = rssMiB();
        BufferPoolMXBean dp = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream().filter(b -> b.getName().equals("direct")).findFirst().orElseThrow();
        System.out.printf("다이렉트 버퍼 200 MiB   RSS %+4d · NMT %s · BufferPool direct %d개 %d MiB · 힙 used %d MiB%n", rss3 - rss2, grown(diff(m2, m3), 2), dp.getCount(), dp.getMemoryUsed() >> 20,
                ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() >> 20);
        // 4) FFM 세그먼트 200 MiB (할당만, 그다음 만지기)
        Arena arena = Arena.ofShared();
        MemorySegment seg = arena.allocate(200L << 20);
        Map<String, Long> m4 = nmtCommitted(); long rss4 = rssMiB();
        System.out.printf("FFM allocate 200 MiB    RSS %+4d · NMT %s%n", rss4 - rss3, grown(diff(m3, m4), 2));
        for (long off = 0; off < seg.byteSize(); off += 4096) seg.set(ValueLayout.JAVA_BYTE, off, (byte) 1);
        long rss5 = rssMiB();
        System.out.printf("  └ 그 세그먼트를 다 만짐 RSS %+4d%n", rss5 - rss4);
        // 5) 메모리 맵 파일 200 MiB
        Path f = Files.createTempFile("offheap", ".bin");
        try (FileChannel ch = FileChannel.open(f, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            ch.write(ByteBuffer.wrap(new byte[1]), (200L << 20) - 1);
            MappedByteBuffer mb = ch.map(FileChannel.MapMode.READ_WRITE, 0, 200L << 20);
            Map<String, Long> m6 = nmtCommitted(); long rss6 = rssMiB();
            BufferPoolMXBean mp = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream().filter(b -> b.getName().equals("mapped")).findFirst().orElseThrow();
            System.out.printf("파일 200 MiB 매핑       RSS %+4d · NMT 합계 %+.1f · BufferPool mapped %d MiB%n", rss6 - rss5, (m6.get("Total") - m4.get("Total")) / 1024.0, mp.getMemoryUsed() >> 20);
            long sum = 0;
            for (int off = 0; off < mb.capacity(); off += 4096) sum += mb.get(off);
            long rss7 = rssMiB();
            System.out.printf("  └ 매핑을 다 읽음        RSS %+4d (파일 페이지 캐시, 다른 프로세스와 공유 가능)%n", rss7 - rss6);
            sink = sum;
        }
        Files.delete(f);
        Map<String, Long> fin = nmtCommitted();
        System.out.printf("끝: RSS %d MiB · 힙 committed %d MiB · NMT 합계 committed %.1f MiB%n", rssMiB(), ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getCommitted() >> 20, fin.get("Total") / 1024.0);
        System.out.println("끝의 상위: " + top(fin, 6));
        sink = direct; sink = seg;
        never.countDown();
    }

    static void touch() throws Exception {
        MemoryUsage h = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long r0 = rssMiB();
        System.out.printf("시작: 힙 committed %d MiB · RSS %d MiB%n", h.getCommitted() >> 20, r0);
        List<byte[]> keep = new ArrayList<>();
        for (int i = 0; i < 2400; i++) keep.add(new byte[255 << 10]);       // 255 KiB: G1 영역(1 MiB)에 4개씩 딱 들어가게
        System.out.printf("600 MiB 할당 후: 힙 committed %d MiB · RSS %d MiB%n", ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getCommitted() >> 20, rssMiB());
        sink = keep;
    }

    static void shrink() throws Exception {
        List<byte[]> keep = new ArrayList<>();
        for (int i = 0; i < 1600; i++) keep.add(new byte[255 << 10]);
        System.out.printf("400 MiB 쥠: 힙 committed %d MiB · RSS %d MiB%n", committed(), rssMiB());
        keep = null;
        for (int s = 1; s <= 4; s++) {
            Thread.sleep(1000);
            System.out.printf("버리고 %d초 뒤(GC 안 부름): 힙 used %d · committed %d MiB · RSS %d MiB%n", s, ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() >> 20, committed(), rssMiB());
        }
        System.gc();
        Thread.sleep(300);
        System.out.printf("System.gc() 뒤: 힙 committed %d MiB · RSS %d MiB%n", committed(), rssMiB());
    }
    static long committed() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getCommitted() >> 20; }

    static void arena() throws Exception {
        long r0 = rssMiB();
        Map<String, Long> n0 = nmtCommitted();
        List<Arena> pinned = Collections.synchronizedList(new ArrayList<>());
        for (int t = 0; t < 16; t++) {                    // 스레드 16개를 차례로(동시에가 아니라) 실행
            Thread th = new Thread(() -> {
                List<Arena> as = new ArrayList<>();
                for (int i = 0; i < 5000; i++) { Arena ar = Arena.ofConfined(); ar.allocate(4096); as.add(ar); }   // malloc 4 KiB × 5,000 = 20 MiB
                for (int i = 0; i < as.size() - 1; i++) as.get(i).close();                                          // free — 마지막 하나만 남김
                pinned.add(as.get(as.size() - 1));
            });
            th.start();
            th.join();
        }
        Thread.sleep(300);
        Map<String, Long> n1 = nmtCommitted();
        System.out.printf("스레드 16개가 차례로 네이티브 20 MiB를 malloc했다 거의 다 free → RSS 시작 %d MiB → 끝 %d MiB (%+d) · NMT 합계 %+.1f MiB · 실제로 남은 것은 4 KiB × 16%n",
                r0, rssMiB(), rssMiB() - r0, (n1.getOrDefault("Total", 0L) - n0.getOrDefault("Total", 0L)) / 1024.0);
    }
}

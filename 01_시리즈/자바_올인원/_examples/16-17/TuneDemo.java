import java.lang.management.*;
import java.nio.file.*;
import java.util.*;

/**
 * 16-17 GC 튜닝 실전 — 같은 '서버 흉내' 부하에서 목표(처리량·지연·메모리)를 재고, 힙 크기·GC 종류·흔한 플래그를
 * 하나씩 바꿔 비교해요. 기본 최대 힙(MaxRAMPercentage), 압축 객체 헤더(JEP 519), 문자열 중복 제거도 확인해요.
 *   javac -d out TuneDemo.java && java -Dstdout.encoding=UTF-8 -cp out TuneDemo
 */
public class TuneDemo {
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
    /** work 부하를 3번 돌려 지표마다 중앙값 */
    static String work3(String... args) throws Exception {
        List<Map<String, String>> runs = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Map<String, String> m = new HashMap<>();
            for (String kv : result(args).split(" ")) { String[] p = kv.split("="); if (p.length == 2) m.put(p[0], p[1]); }
            runs.add(m);
        }
        java.util.function.Function<String, Double> med = k -> runs.stream().mapToDouble(m -> Double.parseDouble(m.getOrDefault(k, "NaN"))).sorted().toArray()[1];
        java.util.function.Function<String, String> rng = k -> { double[] v = runs.stream().mapToDouble(m -> Double.parseDouble(m.getOrDefault(k, "NaN"))).sorted().toArray(); return String.format("%.0f~%.0f", v[0], v[2]); };
        return String.format("처리량 %3.0f 요청/ms(%s) · 최대 지연 %5.1f ms · 1 ms 넘은 요청 %,5.0f · GC 정지 %,5.0f번 %,5.0f ms(%4.1f%%) · 커밋 최대 %,5.0f MiB · RSS %,5.0f MiB",
                med.apply("tput"), rng.apply("tput"), med.apply("max"), med.apply("slow"), med.apply("gcn"), med.apply("gcms"), med.apply("gcpct"), med.apply("commit"), med.apply("rss"));
    }
    static volatile Object sink;

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        defaults();
        heapSize();
        goals();
        youngSize();
        footprint();
        dedup();
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "work" -> work(Integer.getInteger("liveMB", 64), Integer.getInteger("secs", 5));
            case "objects" -> objects();
            case "strings" -> strings();
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // ---------- 서버 흉내 부하 ----------
    // 살아 있는 데이터: liveMB만큼의 1 KiB 항목(요청마다 하나씩 교체 → 한동안 살다 죽음)
    // 요청 하나: 임시 객체 약 24 KiB를 만들고 버림. 요청마다 걸린 시간을 재서 GC 정지가 꼬리 지연으로 보이게 함
    static void work(int liveMB, int secs) throws Exception {
        int entries = liveMB * 1024;
        byte[][] live = new byte[entries][];
        for (int i = 0; i < entries; i++) live[i] = new byte[1024];
        long[] buckets = new long[64];                          // 2의 거듭제곱 ns 구간
        long max = 0, n = 0, slow1ms = 0;
        long g0 = gcCount(), t0 = gcTime();
        long start = System.nanoTime(), end = start + secs * 1_000_000_000L;
        long maxCommitted = 0;
        int idx = 0;
        while (true) {
            long s = System.nanoTime();
            if (s > end) break;
            // 요청 처리
            Object[] tmp = new Object[16];
            for (int k = 0; k < 16; k++) tmp[k] = new byte[1500];
            live[idx] = new byte[1024];
            idx = (idx + 7919) % entries;
            sink = tmp;
            long d = System.nanoTime() - s;
            buckets[63 - Long.numberOfLeadingZeros(Math.max(1, d))]++;
            if (d > max) max = d;
            if (d > 1_000_000) slow1ms++;
            n++;
            if ((n & 0xFFFF) == 0) maxCommitted = Math.max(maxCommitted, ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getCommitted());
        }
        double el = (System.nanoTime() - start) / 1e9;
        System.out.printf("RESULT tput=%.1f max=%.2f slow=%d gcn=%d gcms=%d gcpct=%.1f commit=%d rss=%d p999=%s%n",
                n / el / 1000, max / 1e6, slow1ms, gcCount() - g0, gcTime() - t0, (gcTime() - t0) / (el * 10), maxCommitted >> 20, rssMiB(), pct(buckets, n, 0.999).replace(" ", ""));
        sink = live;
    }
    static String pct(long[] b, long n, double p) {
        long target = (long) Math.ceil(n * p), acc = 0;
        for (int i = 0; i < b.length; i++) { acc += b[i]; if (acc >= target) { double ns = 1L << (i + 1); return ns >= 1e6 ? String.format("≤%5.1f ms", ns / 1e6) : String.format("≤%5.1f µs", ns / 1e3); } }
        return "?";
    }
    // 정지(멈춤)만 셈: ZGC·Shenandoah의 'Cycles', G1의 'Concurrent GC' 빈은 동시 작업 시간이라 뺌
    static List<GarbageCollectorMXBean> pauseBeans() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().filter(b -> !b.getName().contains("Cycles") && !b.getName().contains("Concurrent")).toList();
    }
    static long gcCount() { return pauseBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionCount).sum(); }
    static long gcTime() { return pauseBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionTime).sum(); }
    static long rssMiB() {
        try { return Files.readAllLines(Path.of("/proc/self/status")).stream().filter(l -> l.startsWith("VmRSS")).mapToLong(l -> Long.parseLong(l.replaceAll("\\D", ""))).findFirst().orElse(0) >> 10; }
        catch (Exception e) { return -1; }
    }

    // ---------- ⓪ 기본 최대 힙 ----------
    static void defaults() throws Exception {
        System.out.println("⓪ 아무 옵션 없을 때의 힙 — 이 컨테이너의 메모리와 CPU 기준");
        long mem = Long.parseLong(Files.readAllLines(Path.of("/proc/meminfo")).get(0).replaceAll("\\D", "")) >> 10;
        System.out.printf("   /proc/meminfo 전체 %,d MiB · CPU %d개%n", mem, Runtime.getRuntime().availableProcessors());
        Process gi = new ProcessBuilder(java(), "-Xlog:gc+init", "-version").redirectErrorStream(true).start();
        new String(gi.getInputStream().readAllBytes()).lines().filter(l -> l.contains("Memory:") || l.contains("Heap Max Capacity")).forEach(l -> System.out.println("   -Xlog:gc+init → " + l.replaceAll("^\\[[^]]*\\]\\[[^]]*\\]\\[[^]]*\\] ", "")));
        gi.waitFor();
        for (String[] opt : new String[][] { {}, { "-XX:MaxRAMPercentage=75" }, { "-Xmx2g" } }) {
            List<String> args = new ArrayList<>(Arrays.asList(opt));
            args.addAll(List.of("-XX:+PrintFlagsFinal", "-version"));
            List<String> cmd = new ArrayList<>(List.of(java()));
            cmd.addAll(args);
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            List<String> out = new String(p.getInputStream().readAllBytes()).lines().toList();
            p.waitFor();
            String max = flag(out, "MaxHeapSize"), init = flag(out, "InitialHeapSize"), gc = out.stream().filter(l -> l.matches(".*bool Use\\w+GC\\s+= true.*")).map(l -> l.trim().split("\\s+")[1]).findFirst().orElse("?");
            System.out.printf("   %-26s 최대 힙 %,6d MiB · 시작 힙 %,5d MiB · %s%n", opt.length == 0 ? "(옵션 없음)" : String.join(" ", opt), Long.parseLong(max) >> 20, Long.parseLong(init) >> 20, gc);
        }
    }
    static String flag(List<String> out, String name) {
        return out.stream().filter(l -> l.matches(".*\\s" + name + "\\s+=.*")).map(l -> l.split("=")[1].trim().split("\\s+")[0]).findFirst().orElse("0");
    }

    // ---------- ① 힙 크기 ----------
    static void heapSize() throws Exception {
        System.out.println("① 힙 크기만 바꾸기 — 살아 있는 데이터 64 MiB, G1, 5초");
        for (String x : List.of("128m", "192m", "256m", "512m", "1g", "2g"))
            System.out.printf("   -Xmx%-5s %s%n", x, work3("-Xmx" + x, "-DliveMB=64", "TuneDemo", "work"));
        System.out.printf("   -Xms1g -Xmx1g %s%n", work3("-Xms1g", "-Xmx1g", "-DliveMB=64", "TuneDemo", "work"));
    }

    // ---------- ② 목표별 GC ----------
    static void goals() throws Exception {
        System.out.println("② 목표에 따라 — 같은 부하, -Xmx512m");
        String[][] cfgs = { { "Parallel(처리량)", "-XX:+UseParallelGC" }, { "G1 기본", "-XX:+UseG1GC" }, { "G1 MaxGCPauseMillis=20", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=20" },
                { "ZGC(지연)", "-XX:+UseZGC" }, { "Serial(메모리·CPU 적게)", "-XX:+UseSerialGC" } };
        for (String[] c : cfgs) {
            List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length));
            args.addAll(List.of("-Xmx512m", "-DliveMB=64", "TuneDemo", "work"));
            System.out.printf("   %-24s %s%n", c[0], work3(args.toArray(String[]::new)));
        }
    }

    // ---------- ③ 영 세대 크기 ----------
    static void youngSize() throws Exception {
        System.out.println("③ G1에 -Xmn을 고정하면 — -Xmx512m");
        for (String[] c : new String[][] { { "G1 기본(적응형 영 세대)" }, { "G1 -Xmn32m", "-Xmn32m" }, { "G1 -Xmn300m", "-Xmn300m" } }) {
            List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length));
            args.addAll(List.of("-XX:+UseG1GC", "-Xmx512m", "-DliveMB=64", "TuneDemo", "work"));
            System.out.printf("   %-24s %s%n", c[0], work3(args.toArray(String[]::new)));
        }
    }

    // ---------- ④ 압축 객체 헤더 ----------
    static void objects() throws Exception {
        record Point(int x, int y) {}
        Object[] keep = new Object[3_000_000];
        for (int i = 0; i < keep.length; i++) keep[i] = new Point(i, -i);
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(100); }
        long used = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        long t = System.nanoTime();
        long s = 0;
        for (int r = 0; r < 20; r++) for (Object o : keep) s += ((Point) o).x();
        System.out.printf("RESULT 작은 객체(record Point(int,int)) 300만 개 + 배열 → GC 후 힙 %,d MiB(배열 칸을 뺀 객체당 약 %.1f 바이트) · 20번 훑기 %.0f ms%n", used >> 20,
                (used - 4.0 * keep.length - 16) / keep.length, (System.nanoTime() - t) / 1e6);
        sink = s;
    }
    static void footprint() throws Exception {
        System.out.println("④ 메모리 목표 — 압축 객체 헤더(JDK 25 JEP 519, -XX:+UseCompactObjectHeaders)");
        System.out.println("   기본        " + result("-Xmx1g", "TuneDemo", "objects"));
        System.out.println("   압축 헤더   " + result("-Xmx1g", "-XX:+UseCompactObjectHeaders", "TuneDemo", "objects"));
        System.out.println("   ① 부하(-Xmx512m) 기본     " + work3("-Xmx512m", "-DliveMB=64", "TuneDemo", "work"));
        System.out.println("   ① 부하(-Xmx512m) 압축 헤더 " + work3("-Xmx512m", "-XX:+UseCompactObjectHeaders", "-DliveMB=64", "TuneDemo", "work"));
    }

    // ---------- ⑤ 문자열 중복 제거 ----------
    static void strings() throws Exception {
        String[] keep = new String[1_000_000];
        for (int i = 0; i < keep.length; i++) keep[i] = new String(("status-" + (i % 100) + "-active-member").toCharArray());   // 내용이 같은 문자열 100종류
        for (int i = 0; i < 8; i++) { System.gc(); Thread.sleep(150); }   // 중복 제거는 몇 번의 GC를 살아남은 문자열을 백그라운드에서 처리
        long used = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        System.out.printf("RESULT 같은 내용 100종류 × 문자열 100만 개 → GC 후 힙 %,d MiB%n", used >> 20);
        sink = keep;
    }
    static void dedup() throws Exception {
        System.out.println("⑤ 문자열 중복 제거(-XX:+UseStringDeduplication)");
        for (String gc : List.of("-XX:+UseG1GC", "-XX:+UseParallelGC")) {
            System.out.printf("   %-20s 끔 %s%n", gc.substring(8), result(gc, "-Xmx1g", "TuneDemo", "strings"));
            System.out.printf("   %-20s 켬 %s%n", gc.substring(8), result(gc, "-Xmx1g", "-XX:+UseStringDeduplication", "TuneDemo", "strings"));
        }
    }
}

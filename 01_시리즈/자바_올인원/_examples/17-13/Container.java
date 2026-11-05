import java.io.*;
import java.lang.management.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.Collectors;

/**
 * 17-13 컨테이너 환경의 JVM — cgroup(v1)으로 메모리·CPU를 실제로 제한한 자식 JVM을 띄워
 * ① JVM이 보는 CPU·메모리와 그에 따른 기본값(GC·힙·스레드 수), ② 두 가지 메모리 부족(자바 OOM vs 커널 OOM 킬),
 * ③ CPU 할당량 스로틀링이 지연에 주는 영향, ④ CPU 제한과 시작 시간을 재요.
 * (cgroup 파일 시스템에 쓸 수 있는 리눅스에서 root로 실행해야 해요. 이 노트의 실습 환경은 cgroup v1이었어요.)
 *   javac -d out Container.java && java -Dstdout.encoding=UTF-8 -cp out Container
 */
public class Container {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static Path MEM, CPU, CPUSET;
    static int seq;

    /** cgroup 하나를 만들어 설정을 쓰고, 그 안에서 자바를 실행한 뒤 지움 */
    record Res(int exit, List<String> out, Map<String, String> stats) {}
    static Res inCgroup(Map<String, String> mem, Map<String, String> cpu, Map<String, String> cpuset, List<String> jvmArgs) throws Exception {
        String name = "jvmlab" + (++seq);
        List<Path> made = new ArrayList<>();
        StringBuilder join = new StringBuilder();
        if (mem != null) { Path p = MEM.resolve(name); Files.createDirectory(p); made.add(p); for (var e : mem.entrySet()) Files.writeString(p.resolve(e.getKey()), e.getValue()); join.append("echo $$ > ").append(p.resolve("cgroup.procs")).append("; "); }
        if (cpu != null) { Path p = CPU.resolve(name); Files.createDirectory(p); made.add(p); for (var e : cpu.entrySet()) Files.writeString(p.resolve(e.getKey()), e.getValue()); join.append("echo $$ > ").append(p.resolve("cgroup.procs")).append("; "); }
        if (cpuset != null) {
            Path p = CPUSET.resolve(name); Files.createDirectory(p); made.add(p);
            Files.writeString(p.resolve("cpuset.mems"), Files.readString(CPUSET.resolve("cpuset.mems")).trim());
            for (var e : cpuset.entrySet()) Files.writeString(p.resolve(e.getKey()), e.getValue());
            join.append("echo $$ > ").append(p.resolve("cgroup.procs")).append("; ");
        }
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(jvmArgs);
        String script = join + "exec " + cmd.stream().map(s -> "'" + s + "'").collect(Collectors.joining(" "));
        Process pr = new ProcessBuilder("sh", "-c", script).redirectErrorStream(true).start();
        List<String> out = new String(pr.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        int exit = pr.waitFor();
        Map<String, String> stats = new LinkedHashMap<>();
        for (Path p : made) {
            if (p.startsWith(MEM)) { stats.put("failcnt", Files.readString(p.resolve("memory.failcnt")).trim()); stats.put("max_usage", String.valueOf(Long.parseLong(Files.readString(p.resolve("memory.max_usage_in_bytes")).trim()) >> 20));
                Files.readAllLines(p.resolve("memory.oom_control")).stream().filter(l -> l.startsWith("oom_kill ")).findFirst().ifPresent(l -> stats.put("oom_kill", l.split(" ")[1])); }
            if (p.startsWith(CPU)) for (String l : Files.readAllLines(p.resolve("cpu.stat"))) { String[] kv = l.split(" "); stats.put(kv[0], kv[1]); }
        }
        Thread.sleep(100);
        for (Path p : made) { for (int t = 0; t < 20; t++) { try { Files.delete(p); break; } catch (IOException e) { Thread.sleep(100); } } }
        return new Res(exit, out, stats);
    }
    static Map<String, String> M(String... kv) { Map<String, String> m = new LinkedHashMap<>(); for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]); return m; }
    static List<String> L(String... a) { return new ArrayList<>(List.of(a)); }
    static String result(Res r) { return r.out().stream().filter(l -> l.startsWith("RESULT")).findFirst().map(l -> l.substring(7)).orElse(String.join(" / ", r.out())); }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        String memLine = Files.readAllLines(Path.of("/proc/self/cgroup")).stream().filter(l -> l.matches("\\d+:memory:.*")).findFirst().orElseThrow();
        MEM = Path.of("/sys/fs/cgroup/memory" + memLine.substring(memLine.indexOf("memory:") + 7));
        CPU = Path.of("/sys/fs/cgroup/cpu");
        CPUSET = Path.of("/sys/fs/cgroup/cpuset");
        System.out.printf("실습 환경: 호스트 CPU %d개 · 이 셸의 메모리 cgroup 한도 %,d MiB (cgroup v1)%n%n", Runtime.getRuntime().availableProcessors(), Long.parseLong(Files.readString(MEM.resolve("memory.limit_in_bytes")).trim()) >> 20);
        sees();
        oom();
        throttle();
        startup();
    }

    // =============== ① JVM이 보는 것 ===============
    static void sees() throws Exception {
        System.out.println("① 컨테이너 제한에 따라 JVM이 고르는 기본값");
        System.out.println("   제한                                     CPU  GC                 최대 힙   CICompilerCount  ParallelGCThreads  공용 ForkJoin 병렬도");
        Object[][] cs = {
                { "제한 없음", null, null, null, L() },
                { "메모리 512 MiB", M("memory.limit_in_bytes", "536870912"), null, null, L() },
                { "메모리 2 GiB", M("memory.limit_in_bytes", "2147483648"), null, null, L() },
                { "메모리 512 MiB + MaxRAMPercentage=75", M("memory.limit_in_bytes", "536870912"), null, null, L("-XX:MaxRAMPercentage=75") },
                { "메모리 512 MiB + -UseContainerSupport", M("memory.limit_in_bytes", "536870912"), null, null, L("-XX:-UseContainerSupport") },
                { "CPU 할당량 0.5개", null, M("cpu.cfs_quota_us", "50000"), null, L() },
                { "CPU 할당량 1.5개", null, M("cpu.cfs_quota_us", "150000"), null, L() },
                { "cpuset 1개(cpu 0)", null, null, M("cpuset.cpus", "0"), L() },
                { "cpu.shares 512(가중치만)", null, M("cpu.shares", "512"), null, L() },
                { "CPU 0.5개 + ActiveProcessorCount=2", null, M("cpu.cfs_quota_us", "50000"), null, L("-XX:ActiveProcessorCount=2") },
        };
        for (Object[] c : cs) {
            @SuppressWarnings("unchecked") List<String> args = new ArrayList<>((List<String>) c[4]);
            args.addAll(List.of("Container", "probe"));
            @SuppressWarnings("unchecked") Res r = inCgroup((Map<String, String>) c[1], (Map<String, String>) c[2], (Map<String, String>) c[3], args);
            String[] p = result(r).split("\\|");
            System.out.printf("   %-40s %3s  %-17s %6s   %10s       %10s          %6s%n", c[0], p[0], p[1], p[2], p[3], p[4], p[5]);
        }
    }

    // =============== ② 두 가지 메모리 부족 ===============
    static void oom() throws Exception {
        System.out.println("\n② 메모리 256 MiB 컨테이너에서 메모리 부족 — 힙에 살아 있는 데이터 + 힙 밖(direct 버퍼)");
        Object[][] cs = {
                { "기본 힙 설정, 힙 200 MiB 필요", L("Container", "hog", "200", "0") },
                { "MaxRAMPercentage=50, 힙 100 + direct 50 MiB", L("-XX:MaxRAMPercentage=50", "Container", "hog", "100", "50") },
                { "MaxRAMPercentage=90, 힙 150 + direct 100 MiB", L("-XX:MaxRAMPercentage=90", "Container", "hog", "150", "100") },
        };
        for (Object[] c : cs) {
            @SuppressWarnings("unchecked") Res r = inCgroup(M("memory.limit_in_bytes", String.valueOf(256L << 20)), null, null, (List<String>) c[1]);
            String last = r.out().stream().filter(l -> l.startsWith("RESULT") || l.contains("Error") || l.contains("Exception")).map(l -> l.replaceAll("^RESULT ", "")).limit(2).collect(Collectors.joining(" / "));
            System.out.printf("   %-42s 종료 코드 %3d · 최대 사용 %s MiB · 한도 도달 %s번 · OOM 킬 %s · 출력: %s%n", c[0], r.exit(), r.stats().get("max_usage"), r.stats().get("failcnt"), r.stats().getOrDefault("oom_kill", "?"), last.isEmpty() ? "(없음)" : last);
        }
    }

    // =============== ③ CPU 스로틀링 ===============
    static void throttle() throws Exception {
        System.out.println("\n③ CPU 할당량과 스로틀링 — 요청 스레드(2 ms 계산 + 8 ms 쉼) + 배경 스레드 2개가 CPU를 계속 씀(수요 약 2.2개), 5초");
        Object[][] cs = {
                { "제한 없음", null },
                { "할당량 1개(주기 100 ms)", M("cpu.cfs_quota_us", "100000", "cpu.cfs_period_us", "100000") },
                { "할당량 1개(주기 10 ms)", M("cpu.cfs_period_us", "10000", "cpu.cfs_quota_us", "10000") },
                { "할당량 2개(주기 100 ms)", M("cpu.cfs_quota_us", "200000", "cpu.cfs_period_us", "100000") },
        };
        for (Object[] c : cs) {
            @SuppressWarnings("unchecked") Res r = inCgroup(null, (Map<String, String>) c[1], null, L("Container", "lat"));
            String th = c[1] == null ? "" : String.format(" · 스로틀 %s/%s 주기, 멈춘 시간 %.0f ms", r.stats().get("nr_throttled"), r.stats().get("nr_periods"), Long.parseLong(r.stats().get("throttled_time")) / 1e6);
            System.out.printf("   %-26s %s%s%n", c[0], result(r), th);
        }
    }

    // =============== ④ 시작 시간 ===============
    static void startup() throws Exception {
        System.out.println("\n④ CPU 할당량과 시작 — 작은 작업(문자열·컬렉션·스트림 준비) 끝날 때까지의 벽시계 (7번 중앙값)");
        for (String q : new String[] { null, "100000", "50000", "20000" }) {
            double[] t = new double[7];
            for (int i = 0; i < 7; i++) {
                long s = System.nanoTime();
                inCgroup(null, q == null ? null : M("cpu.cfs_quota_us", q), null, L("Container", "boot"));
                t[i] = (System.nanoTime() - s) / 1e6;
            }
            Arrays.sort(t);
            System.out.printf("   %-14s %6.0f ms%n", q == null ? "제한 없음" : "CPU " + (Integer.parseInt(q) / 100_000.0) + "개", t[3]);
        }
    }

    // =============== 자식들 ===============
    static volatile long sink;
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "probe" -> {
                var hs = ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class);
                String gc = ManagementFactory.getGarbageCollectorMXBeans().get(0).getName().replace(" Young Generation", "").replace("Copy", "Serial");
                System.out.printf("RESULT %d|%s|%d MiB|%s|%s|%d%n", Runtime.getRuntime().availableProcessors(), gc, Runtime.getRuntime().maxMemory() >> 20,
                        hs.getVMOption("CICompilerCount").getValue(), hs.getVMOption("ParallelGCThreads").getValue(), ForkJoinPool.commonPool().getParallelism());
            }
            case "hog" -> {
                int heapMB = Integer.parseInt(a[1]), directMB = Integer.parseInt(a[2]);
                List<byte[]> keep = new ArrayList<>();
                List<ByteBuffer> direct = new ArrayList<>();
                try {
                    for (int i = 0; i < heapMB; i++) { byte[] b = new byte[1 << 20]; Arrays.fill(b, (byte) 1); keep.add(b); }
                    for (int i = 0; i < directMB; i++) { ByteBuffer d = ByteBuffer.allocateDirect(1 << 20); for (int k = 0; k < d.capacity(); k += 4096) d.put(k, (byte) 1); direct.add(d); }
                    System.out.println("RESULT 다 잡음: 힙 " + keep.size() + " MiB, direct " + direct.size() + " MiB, 최대 힙 " + (Runtime.getRuntime().maxMemory() >> 20) + " MiB");
                } catch (OutOfMemoryError e) {
                    int got = keep.size();
                    keep.clear();
                    System.out.println("RESULT 자바 " + e + " (힙 " + got + " MiB에서)");
                }
            }
            case "lat" -> {
                for (int k = 0; k < 2; k++) Thread.ofPlatform().daemon().start(() -> { long x = 0; while (true) { x++; if ((x & 0xFFFFFF) == 0) sink = x; } });
                List<Double> lat = new ArrayList<>();
                long end = System.nanoTime() + 5_000_000_000L;
                while (System.nanoTime() < end) {
                    long t = System.nanoTime(), w = t + 2_000_000;
                    long x = 0; while (System.nanoTime() < w) x++;
                    sink = x;
                    lat.add((System.nanoTime() - t) / 1e6);
                    Thread.sleep(8);
                }
                double[] s = lat.stream().mapToDouble(Double::doubleValue).sorted().toArray();
                System.out.printf("RESULT 요청 %d개 · p50 %.1f · p99 %.1f · 최대 %.1f ms%n", s.length, s[s.length / 2], s[(int) Math.ceil(s.length * 0.99) - 1], s[s.length - 1]);
            }
            case "boot" -> {
                TreeMap<String, List<Integer>> m = new TreeMap<>();
                for (int i = 0; i < 20_000; i++) m.computeIfAbsent("k" + (i % 97), k -> new ArrayList<>()).add(i);
                sink = m.values().stream().mapToLong(l -> l.stream().mapToLong(Integer::longValue).sum()).sum() + String.format("%d %s", m.size(), m.firstKey()).length();
            }
            default -> throw new IllegalArgumentException(a[0]);
        }
    }
}

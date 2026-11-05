import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;
import java.util.zip.Deflater;
import jdk.jfr.*;
import jdk.jfr.consumer.*;

/**
 * 18-05 JFR과 JDK Mission Control — 섞인 일(자바 계산, 네이티브 압축, 락 경합, 할당, 예외, 직접 만든 이벤트)을 하는 JVM을
 * JFR 없이 / default / profile로 돌려 비용을 재고, 녹화 파일을 jfr 도구로 열어 봐요.
 *   javac -d out JfrLab.java && java -Dstdout.encoding=UTF-8 -cp out JfrLab
 */
public class JfrLab {
    static final Path BIN = Path.of(System.getProperty("java.home"), "bin");
    static final Path DIR = Path.of(System.getProperty("java.io.tmpdir"), "jfrlab");

    // ---------------- 일하는 JVM ----------------
    @Name("demo.Order") @Label("주문 처리") @Category("Demo") @Description("주문 하나를 처리한 시간")
    static class OrderEvent extends Event {
        @Label("주문 번호") long id;
        @Label("품목 수") int items;
    }
    record Order(long id, String customer, int[] items) {}
    static volatile Object sink;
    static final Object LEDGER = new Object();

    static long parseAll(String[] s) {                       // 자바 계산 + 예외 가끔
        long sum = 0;
        for (String x : s) { try { sum += Integer.parseInt(x); } catch (NumberFormatException e) { sum--; } }
        return sum;
    }
    static void slowStep(int n) { if (n % 50 == 0) LockSupportSleep.ms(8); }   // 가끔 느린 단계(메서드 시간 측정 대상)
    static class LockSupportSleep { static void ms(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } } }

    static void work(int seconds, boolean exceptions) throws Exception {
        var os = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        var tmx = java.lang.management.ManagementFactory.getThreadMXBean();
        long cpu0 = os.getProcessCpuTime();
        long end = System.nanoTime() + seconds * 1_000_000_000L;
        AtomicLong parser = new AtomicLong(), zipper = new AtomicLong(), orders = new AtomicLong(), parserCpu = new AtomicLong(), appCpu = new AtomicLong();
        String[] nums = new String[1000];
        for (int i = 0; i < nums.length; i++) nums[i] = (exceptions && i % 97 == 0) ? "x" + i : String.valueOf(i * 7919);   // 97개 중 1개는 숫자가 아님 → 예외
        List<Thread> ts = new ArrayList<>();
        ts.add(Thread.ofPlatform().name("parser").start(() -> { while (System.nanoTime() < end) { sink = parseAll(nums); parser.incrementAndGet(); }
            parserCpu.set(tmx.getCurrentThreadCpuTime()); appCpu.addAndGet(tmx.getCurrentThreadCpuTime()); }));
        ts.add(Thread.ofPlatform().name("zipper").start(() -> {
            byte[] in = new byte[64 * 1024], out = new byte[80 * 1024];
            for (int i = 0; i < in.length; i++) in[i] = (byte) ((i * 31) ^ (i >> 7));
            Deflater d = new Deflater(9);
            while (System.nanoTime() < end) { d.reset(); d.setInput(in); d.finish(); while (!d.finished()) d.deflate(out); zipper.incrementAndGet(); }
            appCpu.addAndGet(tmx.getCurrentThreadCpuTime());
        }));
        for (int k = 0; k < 2; k++)
            ts.add(Thread.ofPlatform().name("ledger-" + k).start(() -> {
                while (System.nanoTime() < end) synchronized (LEDGER) { LockSupportSleep.ms(25); }   // 락을 쥐고 25 ms — 경합
                appCpu.addAndGet(tmx.getCurrentThreadCpuTime());
            }));
        ts.add(Thread.ofPlatform().name("orders").start(() -> {
            long id = 0;
            while (System.nanoTime() < end) {
                OrderEvent ev = new OrderEvent();
                ev.begin();
                int n = (int) (id % 40) + 1;
                List<Order> batch = new ArrayList<>();
                for (int i = 0; i < 200; i++) batch.add(new Order(id, "customer-" + (id % 1000), new int[n]));
                sink = batch;
                slowStep((int) id);
                ev.id = id++; ev.items = n;
                ev.commit();
                orders.incrementAndGet();
            }
            appCpu.addAndGet(tmx.getCurrentThreadCpuTime());
        }));
        for (Thread t : ts) t.join();
        System.out.printf("OPS parser=%d zipper=%d orders=%d parserCpuMs=%d appCpuMs=%d processCpuMs=%d%n", parser.get(), zipper.get(), orders.get(),
                parserCpu.get() / 1_000_000, appCpu.get() / 1_000_000, (os.getProcessCpuTime() - cpu0) / 1_000_000);
    }

    // ---------------- 관찰하는 쪽 ----------------
    record Run(List<String> out, long ms) {}
    static Run run(List<String> cmd) throws Exception {
        long s = System.currentTimeMillis();
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return new Run(out, System.currentTimeMillis() - s);
    }
    static List<String> java(String... args) {
        List<String> c = new ArrayList<>(List.of(BIN.resolve("java").toString()));
        c.addAll(List.of(args));
        return c;
    }
    static Run jfr(String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of(BIN.resolve("jfr").toString()));
        c.addAll(List.of(args));
        return run(c);
    }
    static Map<String, Long> ops(Run r) {
        String l = r.out().stream().filter(x -> x.startsWith("OPS")).findFirst().orElseThrow(() -> new IllegalStateException(String.join("\n", r.out())));
        Map<String, Long> m = new LinkedHashMap<>();
        for (String kv : l.substring(4).split(" ")) m.put(kv.split("=")[0], Long.parseLong(kv.split("=")[1]));
        return m;
    }
    static void print(String title, Run r, int limit) {
        System.out.println("   $ " + title + "  (" + r.ms() + " ms)");
        r.out().stream().filter(l -> !l.isBlank()).limit(limit).forEach(l -> System.out.println("     " + (l.length() > 130 ? l.substring(0, 130) + "…" : l)));
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("work")) { work(Integer.parseInt(a[1]), a.length < 3); return; }
        if (a.length > 0 && a[0].equals("stream")) { stream(); return; }
        Files.createDirectories(DIR);
        String cp = System.getProperty("java.class.path");
        int secs = 4, rounds = 5;

        System.out.println("① 비용 — 같은 일을 4초씩 다섯 바퀴(번갈아), 중앙값 [최소~최대]");
        String[][] modes = { { "없음" }, { "default", "-XX:StartFlightRecording:filename=" + DIR.resolve("d.jfr") },
                { "profile", "-XX:StartFlightRecording:filename=" + DIR.resolve("p.jfr") + ",settings=profile" } };
        Map<String, List<Map<String, Long>>> res = new LinkedHashMap<>();
        for (int round = 0; round < rounds; round++)
            for (String[] m : modes) {
                List<String> c = java();
                if (m.length > 1) c.add(m[1]);
                c.addAll(List.of("-cp", cp, "JfrLab", "work", String.valueOf(secs)));
                res.computeIfAbsent(m[0], k -> new ArrayList<>()).add(ops(run(c)));
            }
        for (var e : res.entrySet()) {
            List<Map<String, Long>> l = e.getValue();
            System.out.printf("   %-8s parser %s · zipper %s · orders %s · 앱 스레드 밖 CPU(JIT·GC·JFR) %s ms%n", e.getKey(),
                    stat(l, m -> m.get("parser")), stat(l, m -> m.get("zipper")), stat(l, m -> m.get("orders")), stat(l, m -> m.get("processCpuMs") - m.get("appCpuMs")));
        }
        for (String f : new String[] { "d.jfr", "p.jfr" }) System.out.printf("   %s %,d KB (4초)%n", f, Files.size(DIR.resolve(f)) / 1024);

        System.out.println("\n② 녹화 하나를 자세히 — profile + CPU 시간 표본(JDK 25 실험적) + 직접 만든 이벤트 문턱 + 메서드 시간 측정");
        Path rec = DIR.resolve("lab.jfr"), jfc = DIR.resolve("lab.jfc");
        Run conf = jfr("configure", "--input", "profile", "+demo.Order#enabled=true", "+demo.Order#threshold=5ms", "jdk.CPUTimeSample#enabled=true", "--output", jfc.toString());
        System.out.println("   $ jfr configure --input profile +demo.Order#enabled=true +demo.Order#threshold=5ms jdk.CPUTimeSample#enabled=true --output lab.jfc → " + conf.out().get(0));
        List<String> c = java("-XX:StartFlightRecording:filename=" + rec + ",settings=" + jfc + ",method-timing=JfrLab::parseAll",
                "-cp", cp, "JfrLab", "work", String.valueOf(secs));
        Process live = new ProcessBuilder(c).redirectErrorStream(true).start();
        Thread.sleep(3500);
        Run v = run(List.of(BIN.resolve("jcmd").toString(), String.valueOf(live.pid()), "JFR.view", "hot-methods"));
        String liveOut = new String(live.getInputStream().readAllBytes(), "UTF-8");
        live.waitFor();
        print("jcmd <pid> JFR.view hot-methods   ← 실행 중인 JVM에 바로", v, 9);
        System.out.println("   일한 결과: " + liveOut.lines().filter(l -> l.startsWith("OPS") || l.contains("Started recording") || l.contains("jfr")).map(String::trim).toList());
        System.out.printf("   파일 %,d KB%n", Files.size(rec) / 1024);
        Run sum = jfr("summary", rec.toString());
        System.out.println("   $ jfr summary — 기록된 이벤트 종류 " + sum.out().stream().filter(l -> l.trim().matches("[a-z]+\\.[A-Za-z.]+\\s+[1-9]\\d*\\s+\\d+")).count() + "개, 많은 순:");
        sum.out().stream().filter(l -> l.trim().matches("[a-z]+\\.[A-Za-z.]+\\s+\\d+\\s+\\d+")).map(l -> l.trim().split("\\s+"))
                .sorted(Comparator.comparingLong((String[] x) -> Long.parseLong(x[1])).reversed()).limit(10)
                .forEach(x -> System.out.printf("     %-36s %,8d개 %,10d B%n", x[0], Long.parseLong(x[1]), Long.parseLong(x[2])));
        for (String view : new String[] { "hot-methods", "cpu-time-hot-methods", "allocation-by-class", "allocation-by-site", "contention-by-site", "gc", "exception-count", "method-timing" }) {
            print("jfr view " + view, jfr("view", "--width", "130", view, rec.toString()), view.equals("gc") ? 6 : 10);
        }
        Run ev = jfr("print", "--events", "demo.Order", "--stack-depth", "2", rec.toString());
        long recorded = ev.out().stream().filter(l -> l.startsWith("demo.Order")).count();
        System.out.printf("   $ jfr print --events demo.Order — 문턱 5 ms를 넘은 것만 %d개 기록 (전체 주문 수는 위 OPS의 orders)%n", recorded);
        ev.out().stream().limit(12).forEach(l -> System.out.println("     " + l));

        System.out.println("\n③ 코드로 읽기 — RecordingFile");
        Map<String, Long> byThread = new TreeMap<>();
        Map<String, Long> cpuByThread = new TreeMap<>();
        try (RecordingFile rf = new RecordingFile(rec)) {
            while (rf.hasMoreEvents()) {
                RecordedEvent e = rf.readEvent();
                String n = e.getEventType().getName();
                if (n.equals("jdk.ExecutionSample")) byThread.merge(e.getThread("sampledThread").getJavaName(), 1L, Long::sum);
                if (n.equals("jdk.CPUTimeSample")) cpuByThread.merge(e.getThread("eventThread") != null ? e.getThread("eventThread").getJavaName() : "?", 1L, Long::sum);
            }
        }
        System.out.println("   jdk.ExecutionSample 스레드별: " + byThread);
        System.out.println("   jdk.CPUTimeSample   스레드별: " + cpuByThread);

        System.out.println("\n④ 실시간으로 받기 — RecordingStream (JDK 14+)");
        print("java JfrLab stream", run(java("-Dstdout.encoding=UTF-8", "-cp", cp, "JfrLab", "stream")), 14);

        try (Stream<Path> s = Files.list(DIR)) { for (Path p : s.toList()) Files.delete(p); }
        Files.delete(DIR);
    }
    static String stat(List<Map<String, Long>> l, java.util.function.ToLongFunction<Map<String, Long>> f) {
        long[] v = l.stream().mapToLong(f).sorted().toArray();
        return String.format("%,d [%,d~%,d]", v[v.length / 2], v[0], v[v.length - 1]);
    }
    static Map<String, Long> avg(List<Map<String, Long>> l) {
        Map<String, Long> m = new LinkedHashMap<>();
        for (String k : l.get(0).keySet()) m.put(k, (long) l.stream().mapToLong(x -> x.get(k)).average().orElse(0));
        return m;
    }

    static void stream() throws Exception {
        List<String> got = Collections.synchronizedList(new ArrayList<>());
        try (RecordingStream rs = new RecordingStream()) {
            rs.enable("jdk.GarbageCollection");
            rs.enable("jdk.CPULoad").withPeriod(Duration.ofSeconds(1));
            rs.enable("jdk.JavaMonitorEnter").withThreshold(Duration.ofMillis(10));
            long t0 = System.nanoTime();
            rs.onEvent("jdk.GarbageCollection", e -> got.add(String.format("%5.0f ms GC %-22s %.2f ms 멈춤", (System.nanoTime() - t0) / 1e6, e.getString("name") + "/" + e.getString("cause"), e.getDuration("sumOfPauses").toNanos() / 1e6)));
            rs.onEvent("jdk.CPULoad", e -> got.add(String.format("%5.0f ms CPU 이 JVM %.0f%% · 기계 %.0f%%", (System.nanoTime() - t0) / 1e6, e.getFloat("jvmUser") * 100, e.getFloat("machineTotal") * 100)));
            rs.onEvent("jdk.JavaMonitorEnter", e -> got.add(String.format("%5.0f ms 락 대기 %.1f ms (%s)", (System.nanoTime() - t0) / 1e6, e.getDuration().toNanos() / 1e6, e.getThread().getJavaName())));
            rs.startAsync();
            Object lock = new Object();
            Thread h = Thread.ofPlatform().start(() -> { synchronized (lock) { LockSupportSleep.ms(40); } });
            Thread.sleep(5);
            Thread w = Thread.ofPlatform().name("waiter").start(() -> { synchronized (lock) { sink = lock; } });
            long until = System.nanoTime() + 2_500_000_000L;
            while (System.nanoTime() < until) sink = new byte[4096];
            System.gc();
            Thread.sleep(1500);
        }
        for (String k : new String[] { "GC", "CPU", "락" }) {
            List<String> l = got.stream().filter(s -> s.contains(" ms " + k + " ")).toList();
            l.stream().limit(3).forEach(System.out::println);
            if (l.size() > 3) System.out.println("   … " + k + " 이벤트 모두 " + l.size() + "개");
        }
    }
}

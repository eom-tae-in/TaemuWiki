import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * 18-02 jcmd 하나로 끝내기 — 바쁜 대상 JVM(살아 있는 데이터 약 300 MiB, 스레드 몇 개)에 jcmd 명령을 하나씩 보내며
 * 명령마다 걸린 시간, 출력 크기, 그리고 그동안 대상 JVM이 멈춘 최대 시간(대상 안의 '딸꾹질 측정기')을 재요.
 *   javac -d out JcmdLab.java && java -Dstdout.encoding=UTF-8 -cp out JcmdLab
 */
public class JcmdLab {
    static final String JCMD = Path.of(System.getProperty("java.home"), "bin", "jcmd").toString();

    // ---------------- 대상 JVM ----------------
    record Order(long id, String customer, int[] items) {}
    static volatile long sink;
    static void target() throws Exception {
        List<Order> live = new ArrayList<>();
        Random r = new Random(1);
        for (int i = 0; i < 1_200_000; i++) live.add(new Order(i, "customer-" + (i % 5000), new int[40]));   // 약 300 MiB 살아 있음
        Map<String, Integer> cache = new ConcurrentHashMap<>();
        for (int k = 0; k < 3; k++) {                                      // 일하는 스레드 3개(쓰레기도 만듦)
            Thread.ofPlatform().name("worker-" + k).daemon().start(() -> {
                long x = 0;
                while (true) { String s = "k" + (x++ % 10_000); cache.merge(s, 1, Integer::sum); if ((x & 0xFFFF) == 0) sink = cache.size(); }
            });
        }
        // 딸꾹질 측정기: 1 ms 자고 깨어나는 데 얼마나 늦었나 → 100 ms마다 그 구간의 최대값을 출력
        long winEnd = System.nanoTime() + 100_000_000L, worst = 0;
        System.out.println("READY " + ProcessHandle.current().pid());
        System.out.flush();
        while (true) {
            long t = System.nanoTime();
            Thread.sleep(1);
            long late = System.nanoTime() - t - 1_000_000;
            worst = Math.max(worst, late);
            if (System.nanoTime() > winEnd) {
                System.out.println("H " + System.currentTimeMillis() + " " + worst / 1_000);   // 마이크로초
                System.out.flush();
                worst = 0;
                winEnd = System.nanoTime() + 100_000_000L;
            }
            if (live.size() == 42) sink++;
        }
    }

    // ---------------- 관찰하는 쪽 ----------------
    record H(long at, long us) {}
    static final List<H> hiccups = Collections.synchronizedList(new ArrayList<>());
    record Run(int exit, List<String> out, long startMs, long endMs) {}
    static Run jcmd(String pid, String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(JCMD, pid));
        c.addAll(List.of(cmd));
        long s = System.currentTimeMillis();
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        int exit = p.waitFor();
        return new Run(exit, out, s, System.currentTimeMillis());
    }
    static long worstDuring(long s, long e) throws InterruptedException {
        Thread.sleep(250);                                                       // 그 구간의 딸꾹질 줄이 도착하길 기다림
        synchronized (hiccups) { return hiccups.stream().filter(h -> h.at() >= s && h.at() <= e + 150).mapToLong(H::us).max().orElse(0); }
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { target(); return; }
        Process t = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Xmx1g", "-XX:NativeMemoryTracking=summary",
                "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "JcmdLab", "target").redirectErrorStream(true).start();
        BufferedReader rd = new BufferedReader(new InputStreamReader(t.getInputStream(), "UTF-8"));
        String line, pid = null;
        while ((line = rd.readLine()) != null) if (line.startsWith("READY")) { pid = line.split(" ")[1]; break; }
        Thread.ofPlatform().daemon().start(() -> {
            try { String l; while ((l = rd.readLine()) != null) if (l.startsWith("H ")) { String[] p = l.split(" "); hiccups.add(new H(Long.parseLong(p[1]), Long.parseLong(p[2]))); } }
            catch (IOException e) { }
        });
        Thread.sleep(3000);                                                      // 데우기
        try {
            commands(pid);
            histogram(pid);
            heapDump(pid);
            setFlag(pid);
            byName();
        } finally { t.destroy(); t.waitFor(); }
    }

    static void commands(String pid) throws Exception {
        Run help = jcmd(pid, "help");
        List<String> cmds = help.out().stream().map(String::trim).filter(l -> l.matches("[A-Z][A-Za-z_]*(\\.[A-Za-z_]+)?")).toList();
        Map<String, Long> groups = cmds.stream().collect(Collectors.groupingBy(c -> c.contains(".") ? c.substring(0, c.indexOf('.')) : c, TreeMap::new, Collectors.counting()));
        System.out.printf("① jcmd <pid> help — 명령 %d개: %s%n", cmds.size(), groups);
        System.out.printf("   기준선(아무 명령 없을 때 대상의 딸꾹질 최대): %.1f ms%n", worstDuring(System.currentTimeMillis() - 1500, System.currentTimeMillis()) / 1000.0);
        System.out.println("\n② 명령별 — jcmd 전체 시간 · 출력 줄 수 · 그동안 대상이 늦어진 최대 시간(1 ms 잠 기준)");
        String[][] list = {
                { "VM.uptime" }, { "VM.version" }, { "VM.command_line" }, { "VM.flags" }, { "VM.flags", "-all" }, { "VM.system_properties" },
                { "Thread.print" }, { "Thread.print", "-l" }, { "Thread.dump_to_file", "-format=json", "/tmp/jcmdlab-threads.json" },
                { "GC.heap_info" }, { "VM.native_memory", "summary" }, { "VM.metaspace" }, { "VM.classloader_stats" }, { "Compiler.codecache" },
                { "VM.info" }, { "VM.stringtable" }, { "PerfCounter.print" }, { "VM.log", "list" },
                { "JFR.start", "name=lab", "duration=30s" }, { "JFR.check" }, { "JFR.dump", "name=lab", "filename=/tmp/jcmdlab.jfr" }, { "JFR.stop", "name=lab" },
                { "GC.run" } };
        for (String[] c : list) {
            Run r = jcmd(pid, c);
            long worst = worstDuring(r.startMs(), r.endMs());
            String first = r.out().stream().skip(1).filter(l -> !l.isBlank()).findFirst().orElse("").trim();
            if (first.length() > 58) first = first.substring(0, 58) + "…";
            System.out.printf("   %-46s %5d ms · %,6d줄 · 대상 지연 최대 %6.1f ms · %s%n", String.join(" ", c), r.endMs() - r.startMs(), r.out().size(), worst / 1000.0, first);
        }
        for (String f : new String[] { "/tmp/jcmdlab-threads.json", "/tmp/jcmdlab.jfr" }) {
            Path p = Path.of(f);
            if (Files.exists(p)) { System.out.printf("   (%s %,d B)%n", f, Files.size(p)); Files.delete(p); }
        }
    }

    static void histogram(String pid) throws Exception {
        System.out.println("\n③ GC.class_histogram — 기본(살아 있는 것만: 먼저 전체 GC) vs -all(쓰레기 포함, GC 없음)");
        for (String[] c : new String[][] { { "GC.class_histogram" }, { "GC.class_histogram", "-all" } }) {
            Run r = jcmd(pid, c);
            long worst = worstDuring(r.startMs(), r.endMs());
            String total = r.out().stream().filter(l -> l.startsWith("Total")).findFirst().orElse("?").replaceAll("\\s+", " ");
            System.out.printf("   %-26s %5d ms · 대상 지연 최대 %6.1f ms · %s%n", String.join(" ", c), r.endMs() - r.startMs(), worst / 1000.0, total);
            r.out().stream().filter(l -> l.matches("\\s*[1-3]:.*")).forEach(l -> System.out.println("       " + l.trim().replaceAll("\\s+", " ")));
        }
    }

    static void heapDump(String pid) throws Exception {
        System.out.println("\n④ GC.heap_dump — 살아 있는 것만(기본) vs -all, 압축(-gz)");
        for (String[] c : new String[][] { { "GC.heap_dump", "/tmp/jcmdlab-1.hprof" }, { "GC.heap_dump", "-all", "/tmp/jcmdlab-2.hprof" }, { "GC.heap_dump", "-gz=1", "/tmp/jcmdlab-3.hprof.gz" } }) {
            Run r = jcmd(pid, c);
            long worst = worstDuring(r.startMs(), r.endMs());
            Path f = Path.of(c[c.length - 1]);
            long size = Files.exists(f) ? Files.size(f) : -1;
            System.out.printf("   %-44s %5d ms · 대상 지연 최대 %7.1f ms · 파일 %,d MiB · %s%n", String.join(" ", c), r.endMs() - r.startMs(), worst / 1000.0, size >> 20,
                    r.out().stream().skip(1).collect(Collectors.joining(" ")).trim());
            Files.deleteIfExists(f);
        }
    }

    static void setFlag(String pid) throws Exception {
        System.out.println("\n⑤ VM.set_flag — 실행 중에 바꿀 수 있는 플래그(manageable)만");
        for (String[] c : new String[][] { { "VM.set_flag", "HeapDumpOnOutOfMemoryError", "true" }, { "VM.set_flag", "HeapDumpPath", "/tmp/dumps" },
                { "VM.set_flag", "MaxHeapSize", "2g" }, { "VM.set_flag", "PrintConcurrentLocks", "true" } }) {
            Run r = jcmd(pid, c);
            System.out.printf("   %-52s → %s%n", String.join(" ", c), r.out().stream().skip(1).collect(Collectors.joining(" ")).trim().replaceAll("^$", "(조용히 성공)"));
        }
        Run f = jcmd(pid, "VM.flags");
        System.out.println("   VM.flags에 보이는 결과: " + Arrays.stream(f.out().get(f.out().size() - 1).split(" ")).filter(s -> s.contains("HeapDump") || s.contains("ConcurrentLocks")).toList());
    }

    static void byName() throws Exception {
        System.out.println("\n⑥ pid 대신 메인 클래스 이름 / 0(모든 JVM)");
        Run r = jcmd("JcmdLab", "VM.uptime");                              // 메인 클래스가 JcmdLab인 JVM 모두(이 프로그램 자신 포함)
        r.out().forEach(l -> System.out.println("   jcmd JcmdLab VM.uptime → " + l));
        Run all = jcmd("0", "VM.version");
        System.out.printf("   jcmd 0 VM.version → JVM %d개에서 응답(첫 줄들: %s)%n", all.out().stream().filter(l -> l.matches("\\d+:")).count(), all.out().stream().filter(l -> l.matches("\\d+:")).toList());
    }
}

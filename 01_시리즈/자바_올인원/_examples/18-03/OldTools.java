import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * 18-03 jps·jstat·jinfo·jmap·jstack — 바쁜 대상 JVM(살아 있는 데이터 약 100 MiB, 쓰레기를 계속 만드는 스레드 2개)에
 * 옛 도구들을 차례로 써 보고, 도구마다 걸린 시간과 대상이 늦어진 최대 시간(대상 안의 딸꾹질 측정기)을 재요.
 *   javac -d out OldTools.java && java -Dstdout.encoding=UTF-8 -cp out OldTools
 */
public class OldTools {
    static final Path BIN = Path.of(System.getProperty("java.home"), "bin");

    // ---------------- 대상 JVM ----------------
    static volatile Object sink;
    static void target(boolean busy) throws Exception {
        List<int[]> live = new ArrayList<>();
        if (busy) {
            for (int i = 0; i < 600_000; i++) live.add(new int[40]);                      // 약 100 MiB 살아 있음
            for (int k = 0; k < 2; k++)
                Thread.ofPlatform().name("allocator-" + k).daemon().start(() -> {     // 쓰레기 공장(초당 수백 MiB)
                    while (true) { sink = new byte[1024]; }
                });
        }
        long winEnd = System.nanoTime() + 100_000_000L, worst = 0;
        System.out.println("READY " + ProcessHandle.current().pid());
        System.out.flush();
        while (true) {
            long t = System.nanoTime();
            Thread.sleep(1);
            worst = Math.max(worst, System.nanoTime() - t - 1_000_000);
            if (System.nanoTime() > winEnd) {
                System.out.println("H " + System.currentTimeMillis() + " " + worst / 1_000);
                System.out.flush();
                worst = 0;
                winEnd = System.nanoTime() + 100_000_000L;
            }
            if (live.size() == 42) sink = live;
        }
    }

    // ---------------- 관찰하는 쪽 ----------------
    record H(long at, long us) {}
    static final List<H> hiccups = Collections.synchronizedList(new ArrayList<>());
    record Run(int exit, List<String> out, long startMs, long endMs) { long ms() { return endMs - startMs; } }
    static Run run(String tool, String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of(BIN.resolve(tool).toString()));
        c.addAll(List.of(args));
        long s = System.currentTimeMillis();
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        int exit = p.waitFor();
        return new Run(exit, out, s, System.currentTimeMillis());
    }
    static long worstDuring(Run r) throws InterruptedException {
        Thread.sleep(250);
        synchronized (hiccups) { return hiccups.stream().filter(h -> h.at() >= r.startMs() && h.at() <= r.endMs() + 150).mapToLong(H::us).max().orElse(0); }
    }
    static Process launch(boolean busy, String... flags) throws Exception {
        List<String> c = new ArrayList<>(List.of(BIN.resolve("java").toString()));
        c.addAll(List.of(flags));
        c.addAll(List.of("-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "OldTools", busy ? "busy" : "idle"));
        return new ProcessBuilder(c).redirectErrorStream(true).start();
    }
    static String waitReady(Process t, boolean meter) throws IOException {
        BufferedReader rd = new BufferedReader(new InputStreamReader(t.getInputStream(), "UTF-8"));
        String line, pid = null;
        while ((line = rd.readLine()) != null) if (line.startsWith("READY")) { pid = line.split(" ")[1]; break; }
        Thread.ofPlatform().daemon().start(() -> {
            try { String l; while ((l = rd.readLine()) != null) if (meter && l.startsWith("H ")) { String[] p = l.split(" "); hiccups.add(new H(Long.parseLong(p[1]), Long.parseLong(p[2]))); } }
            catch (IOException e) { }
        });
        return pid;
    }
    static String cut(String s, int n) { s = s.trim().replaceAll("\\s+", " "); return s.length() > n ? s.substring(0, n) + "…" : s; }
    static void line(String label, Run r, String extra) throws Exception {
        System.out.printf("   %-40s %5d ms · 대상 지연 최대 %7.1f ms · %s%n", label, r.ms(), worstDuring(r) / 1000.0, extra);
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { target(a[0].equals("busy")); return; }
        Process t = launch(true, "-Xmx512m", "-XX:+UseG1GC");
        String pid = waitReady(t, true);
        Thread.sleep(3000);
        try {
            jps(pid);
            jstat(pid);
            jinfo(pid);
            jmap(pid);
            jstack(pid);
            jhsdb(pid);
        } finally { t.destroy(); t.waitFor(); }
        orthogonal();
    }

    static void jps(String pid) throws Exception {
        System.out.println("① jps — 떠 있는 JVM 목록(공유 메모리 파일 hsperfdata를 읽음, 대상에 접속하지 않음)");
        Run r = run("jps", "-l");
        System.out.printf("   jps -l (%d ms): %s%n", r.ms(), r.out().stream().map(l -> cut(l, 40)).toList());
        Run v = run("jps", "-lvm");
        v.out().stream().filter(l -> l.startsWith(pid + " ")).forEach(l -> System.out.println("   jps -lvm → " + Arrays.stream(l.split(" ")).filter(w -> !w.startsWith("-D")).collect(Collectors.joining(" ")) + "  (+ -D 속성들)"));
        Path dir = Path.of(System.getProperty("java.io.tmpdir"), "hsperfdata_" + System.getProperty("user.name"));
        try (Stream<Path> s = Files.list(dir)) {
            System.out.printf("   %s: %s%n", dir, s.map(p -> { try { return p.getFileName() + "(" + Files.size(p) / 1024 + " KiB)"; } catch (IOException e) { return "?"; } }).toList());
        }
    }

    static void jstat(String pid) throws Exception {
        System.out.println("\n② jstat — 성능 카운터를 주기적으로(역시 hsperfdata를 읽음)");
        Run r = run("jstat", "-gcutil", pid, "1000", "4");
        System.out.printf("   jstat -gcutil %s 1000 4  (%d ms, 대상 지연 최대 %.1f ms)%n", "<pid>", r.ms(), worstDuring(r) / 1000.0);
        r.out().forEach(l -> System.out.println("     " + l));
        List<String[]> rows = r.out().stream().skip(1).map(l -> l.trim().split("\\s+")).toList();
        String[] head = r.out().get(0).trim().split("\\s+");
        int ygc = Arrays.asList(head).indexOf("YGC"), ygct = Arrays.asList(head).indexOf("YGCT");
        int dGc = Integer.parseInt(rows.get(rows.size() - 1)[ygc]) - Integer.parseInt(rows.get(0)[ygc]);
        double dT = Double.parseDouble(rows.get(rows.size() - 1)[ygct]) - Double.parseDouble(rows.get(0)[ygct]);
        System.out.printf("   → 3초 동안 영 GC %d번, 그 시간 합 %.3f초 (한 번에 평균 %.1f ms)%n", dGc, dT, dGc == 0 ? 0 : dT * 1000 / dGc);
        for (String opt : new String[] { "-gc", "-gccause", "-class", "-compiler", "-gccapacity" }) {
            Run x = run("jstat", opt, pid);
            System.out.printf("   jstat %-11s %s%n", opt, x.out().get(0).trim().replaceAll("\\s+", " "));
            System.out.printf("   %-17s %s%n", "", x.out().size() > 1 ? x.out().get(1).trim().replaceAll("\\s+", " ") : "");
        }
        Run opts = run("jstat", "-options");
        System.out.println("   jstat -options: " + opts.out());
    }

    static void jinfo(String pid) throws Exception {
        System.out.println("\n③ jinfo — 플래그·시스템 속성 (attach)");
        for (String[] c : new String[][] { { "-flag", "MaxHeapSize" }, { "-flag", "UseG1GC" }, { "-flag", "+HeapDumpOnOutOfMemoryError" }, { "-flag", "HeapDumpOnOutOfMemoryError" },
                { "-flag", "MaxHeapSize=1073741824" }, { "-flag", "-UseG1GC" } }) {
            Run r = run("jinfo", concat(c, pid));
            String msg = String.join(" ", r.out()).replaceAll(".*AttachOperationFailedException: ", "실패: ").replaceAll("\\s+at .*", "");
            System.out.printf("   jinfo %-34s → %s%n", String.join(" ", c), cut(msg, 90).replaceAll("^$", "(조용히 성공)"));
        }
        Run f = run("jinfo", "-flags", pid);
        System.out.printf("   jinfo -flags (%d ms): %s%n", f.ms(), f.out().stream().map(l -> cut(l, 150)).toList());
        Run p = run("jinfo", "-sysprops", pid);
        System.out.printf("   jinfo -sysprops (%d ms): %d줄%n", p.ms(), p.out().size());
    }
    static String[] concat(String[] a, String b) { String[] r = Arrays.copyOf(a, a.length + 1); r[a.length] = b; return r; }

    static void jmap(String pid) throws Exception {
        System.out.println("\n④ jmap — 힙 히스토그램·덤프 (attach, 대상을 세움)");
        for (String opt : new String[] { "-histo:live", "-histo" }) {
            Run r = run("jmap", opt, pid);
            String total = r.out().stream().filter(l -> l.startsWith("Total")).findFirst().orElse("?").replaceAll("\\s+", " ");
            line("jmap " + opt, r, total);
            r.out().stream().filter(l -> l.matches("\\s*[1-2]:.*")).forEach(l -> System.out.println("       " + l.trim().replaceAll("\\s+", " ")));
        }
        Path f = Path.of("/tmp/oldtools.hprof");
        Run d = run("jmap", "-dump:live,format=b,file=" + f, pid);
        line("jmap -dump:live,format=b,file=…", d, (Files.exists(f) ? Files.size(f) >> 20 : -1) + " MiB · " + cut(String.join(" ", d.out()), 60));
        Files.deleteIfExists(f);
        Run c = run("jmap", "-clstats", pid);
        line("jmap -clstats", c, c.out().size() + "줄 · " + cut(c.out().stream().filter(l -> l.startsWith("Total")).findFirst().orElse(""), 60));
        Run h = run("jmap", "-heap", pid);
        System.out.println("   jmap -heap → " + cut(String.join(" | ", h.out()), 120));
    }

    static void jstack(String pid) throws Exception {
        System.out.println("\n⑤ jstack — 스레드 덤프 (attach)");
        for (String[] opt : new String[][] { {}, { "-l" }, { "-e" } }) {
            Run r = run("jstack", concat(opt, pid));
            line("jstack " + String.join(" ", opt), r, r.out().size() + "줄");
            r.out().stream().filter(l -> l.startsWith("\"allocator-0\"")).forEach(l -> System.out.println("       " + cut(l, 150)));
        }
    }

    static void jhsdb(String pid) throws Exception {
        System.out.println("\n⑥ jhsdb — Serviceability Agent: ptrace로 프로세스를 통째로 멈추고 밖에서 메모리를 읽음");
        Run r = run("jhsdb", "jstack", "--pid", pid);
        line("jhsdb jstack --pid", r, r.out().size() + "줄 · " + cut(r.out().stream().filter(l -> l.contains("allocator-0")).findFirst().orElse(String.join(" ", r.out())), 70));
        Run h = run("jhsdb", "jmap", "--heap", "--pid", pid);
        line("jhsdb jmap --heap --pid", h, h.out().size() + "줄");
        h.out().stream().filter(l -> !l.isBlank()).limit(12).forEach(l -> System.out.println("       " + cut(l, 100)));
    }

    static void orthogonal() throws Exception {
        System.out.println("\n⑦ 두 통로는 따로 — hsperfdata(jps·jstat) vs attach(jcmd·jinfo·jmap·jstack)");
        for (String flag : new String[] { "-XX:+DisableAttachMechanism", "-XX:-UsePerfData" }) {
            Process t = launch(false, flag);
            String pid = waitReady(t, false);
            Thread.sleep(500);
            try {
                boolean listed = run("jps").out().stream().anyMatch(l -> l.startsWith(pid + " "));
                Run st = run("jstat", "-gcutil", pid);
                Run jc = run("jcmd", pid, "VM.uptime");
                Run js = run("jstack", pid);
                System.out.printf("   %-28s jps 목록에 %s · jstat %s · jcmd %s · jstack %s%n", flag, listed ? "보임" : "없음",
                        st.exit() == 0 ? "성공" : "실패(" + cut(String.join(" ", st.out()), 40) + ")",
                        jc.exit() == 0 ? "성공" : "실패(" + cut(String.join(" ", jc.out()), 50) + ")",
                        js.exit() == 0 ? "성공" : "실패(" + cut(String.join(" ", js.out()), 50) + ")");
            } finally { t.destroy(); t.waitFor(); }
        }
    }
}

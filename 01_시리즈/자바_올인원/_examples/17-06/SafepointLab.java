import java.lang.management.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import jdk.jfr.Recording;
import jdk.jfr.consumer.*;

/**
 * 17-06 세이프포인트와 TTSP — JIT 코드 속 점검(poll) 명령, 세이프포인트를 부르는 VM 작업들과 핸드셰이크,
 * 점검 없는 구간(배열 복사·채우기·큰 배열 할당·반복문)이 만드는 TTSP, 반복문 점검의 비용, 세이프포인트 편향, 한가한 JVM을 재요.
 *   javac -d out SafepointLab.java && java -Dstdout.encoding=UTF-8 -cp out SafepointLab
 */
public class SafepointLab {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static String result(List<String> out) {
        return out.stream().map(l -> Pattern.compile("RESULT (.*)$").matcher(l)).filter(Matcher::find).findFirst().map(m -> m.group(1)).orElse("?");
    }
    static volatile long sink;
    static volatile boolean stop;

    public static void main(String[] a) throws Throwable {
        if (a.length > 0) { child(a); return; }
        polls();
        vmOps();
        ttsp();
        pollCost();
        bias();
        idle();
    }

    static void child(String[] a) throws Throwable {
        switch (a[0]) {
            case "loopOnly" -> { int[] x = new int[4096]; long s = 0; for (int r = 0; r < 20_000; r++) s += sumArr(x); sink = s; }
            case "ops" -> opsChild();
            case "ttsp" -> ttspChild(a[1]);
            case "cost" -> costChild();
            case "bias" -> biasChild();
            case "idle" -> Thread.sleep(3000);
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // =============== ① 점검 명령 ===============
    static long sumArr(int[] x) { long s = 0; for (int i = 0; i < x.length; i++) s += x[i]; return s; }

    static void polls() throws Exception {
        System.out.println("① C2가 sumArr(int[])에 넣은 세이프포인트 점검 — CompileCommand=print의 {poll} 표시를 셈");
        String[][] cfgs = { {}, { "-XX:+UseSerialGC" }, { "-XX:LoopStripMiningIter=0" } };
        String[] names = { "기본(G1: 1,000번마다 점검)", "Serial(반복문 점검 없음)", "LoopStripMiningIter=0(→1로 바뀜, 매 반복 점검)" };
        for (int k = 0; k < cfgs.length; k++) {
            List<String> args = new ArrayList<>(List.of(cfgs[k]));
            args.addAll(List.of("-XX:CompileCommand=quiet", "-XX:CompileCommand=print,SafepointLab::sumArr", "SafepointLab", "loopOnly"));
            List<String> out = run(args.toArray(String[]::new));
            int start = -1;
            for (int i = 0; i < out.size(); i++) if (out.get(i).startsWith("Compiled method (c2)") && out.get(i).contains("sumArr") && !out.get(i).contains("%")) start = i;
            if (start < 0) { System.out.println("   " + names[k] + ": C2 블록 없음"); continue; }
            int poll = 0, pollRet = 0;
            for (int i = start + 1; i < out.size() && !out.get(i).startsWith("[/MachCode]"); i++) {
                if (out.get(i).contains("{poll}")) poll++;
                if (out.get(i).contains("{poll_return}")) pollRet++;
            }
            System.out.printf("   %-34s 반복문 점검 {poll} %d곳 · 복귀 점검 {poll_return} %d곳 · 설정 UseCountedLoopSafepoints=%s LoopStripMiningIter=%s%n", names[k], poll, pollRet,
                    flag(cfgs[k], "UseCountedLoopSafepoints"), flag(cfgs[k], "LoopStripMiningIter"));
            if (k == 0) dumpPoll(out, start);
        }
    }
    static String flag(String[] cfg, String name) throws Exception {
        List<String> args = new ArrayList<>(List.of(cfg));
        args.addAll(List.of("-XX:+UnlockDiagnosticVMOptions", "-XX:+PrintFlagsFinal", "-version"));
        return run(args.toArray(String[]::new)).stream().filter(l -> l.matches("\\s*\\w+\\s+" + name + "\\s+=.*")).map(l -> l.trim().split("\\s+")[3]).findFirst().orElse("?");
    }
    /** 기본 설정의 C2 코드에서 점검 명령 앞뒤를 objdump로 */
    static void dumpPoll(List<String> out, int start) throws Exception {
        StringBuilder hex = new StringBuilder();
        long base = -1;
        List<Long> polls = new ArrayList<>();
        boolean on = false;
        for (int i = start + 1; i < out.size(); i++) {
            String l = out.get(i);
            if (l.startsWith("[Verified Entry Point]")) { on = true; continue; }
            if (l.startsWith("[Exception Handler]") || l.startsWith("[/MachCode]")) break;
            if (!on) continue;
            Matcher pm = Pattern.compile("^\\s*0x([0-9a-f]+): ;\\s+\\{poll\\}").matcher(l);
            if (pm.find()) { polls.add(Long.parseUnsignedLong(pm.group(1), 16)); continue; }
            Matcher m = Pattern.compile("^\\s*0x([0-9a-f]+): ((?:[0-9a-f]{2,4}\\s*\\|?\\s*)+)$").matcher(l);
            if (m.find()) { if (base < 0) base = Long.parseUnsignedLong(m.group(1), 16); hex.append(m.group(2).replaceAll("[|\\s]", "")); }
        }
        Path bin = Files.createTempFile("sp", ".bin");
        Files.write(bin, HexFormat.of().parseHex(hex.toString()));
        Process p = new ProcessBuilder("objdump", "-D", "-b", "binary", "-m", "i386:x86-64", "-M", "intel", bin.toString()).start();
        List<String> dis = new String(p.getInputStream().readAllBytes()).lines().filter(l -> l.matches("\\s+[0-9a-f]+:\\s.*")).toList();
        Files.delete(bin);
        for (long pa : polls) {
            long off = pa - base;
            for (int i = 0; i < dis.size(); i++) {
                long o = Long.parseLong(dis.get(i).trim().split(":")[0], 16);
                if (o == off) {
                    System.out.printf("     점검 위치 +0x%x (코드 %d바이트 중):%n", off, hex.length() / 2);
                    for (int j = Math.max(0, i - 3); j <= Math.min(dis.size() - 1, i + 1); j++)
                        System.out.println("       " + dis.get(j).replaceAll("\\t", "  ").replaceAll("\\s+$", "") + (j == i ? "      ← {poll}" : ""));
                }
            }
        }
    }

    // =============== ② 세이프포인트를 부르는 것들 ===============
    static abstract class Shape { abstract int f(int x); }
    static final class Sq extends Shape { int f(int x) { return x * x; } }
    static final class Tri extends Shape { int f(int x) { return x * 3; } }
    static long calc(Shape s) { long t = 0; for (int i = 0; i < 1000; i++) t += s.f(i); return t; }
    static void opsChild() throws Exception {
        Thread other = new Thread(() -> { try { Thread.sleep(5000); } catch (InterruptedException e) { } });
        other.start();
        Shape sq = new Sq();
        long s = 0;
        for (int i = 0; i < 20_000; i++) s += calc(sq);                 // C2가 '하위 클래스는 Sq뿐'으로 컴파일
        mark("System.gc()"); System.gc();
        mark("ThreadMXBean.dumpAllThreads"); ManagementFactory.getThreadMXBean().dumpAllThreads(true, true);
        mark("Thread.getAllStackTraces"); Thread.getAllStackTraces();
        mark("다른 스레드의 getStackTrace"); other.getStackTrace();
        mark("findDeadlockedThreads"); ManagementFactory.getThreadMXBean().findDeadlockedThreads();
        mark("새 하위 클래스 로드(CHA 탈최적화)"); Class.forName("SafepointLab$Tri");
        mark("HotSpotDiagnostic.dumpHeap"); Path h = Files.createTempFile("h", ".hprof"); Files.delete(h);
        ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).dumpHeap(h.toString(), true); Files.deleteIfExists(h);
        mark("JFR 기록 시작·끝"); try (Recording r = new Recording()) { r.start(); r.stop(); }
        mark("끝");
        sink = s;
        other.interrupt();
    }
    static void mark(String s) { System.out.print("MARK " + s + "\n"); System.out.flush(); }
    static void vmOps() throws Exception {
        System.out.println("\n② 무엇이 세이프포인트(또는 핸드셰이크)를 부르나 — -Xlog:safepoint,handshake");
        List<String> out = run("-Xlog:safepoint,handshake", "SafepointLab", "ops");
        String cur = "(시작 전)";
        Map<String, List<String>> by = new LinkedHashMap<>();
        Pattern sp = Pattern.compile("Safepoint \"(\\w+)\".*Reaching safepoint: (\\d+) ns, At safepoint: (\\d+) ns");
        Pattern hs = Pattern.compile("Handshake \"(\\w+)\", Targeted threads: (\\d+).*completion time: (\\d+) ns");
        for (String l : out) {
            if (l.startsWith("MARK ")) { cur = l.substring(5); continue; }
            Matcher m = sp.matcher(l);
            if (m.find()) { by.computeIfAbsent(cur, k -> new ArrayList<>()).add(String.format("세이프포인트 %s(모이기 %.1f µs, 일 %.2f ms)", m.group(1), Long.parseLong(m.group(2)) / 1e3, Long.parseLong(m.group(3)) / 1e6)); continue; }
            m = hs.matcher(l);
            if (m.find()) by.computeIfAbsent(cur, k -> new ArrayList<>()).add(String.format("핸드셰이크 %s(대상 %s, %.1f µs)", m.group(1), m.group(2), Long.parseLong(m.group(3)) / 1e3));
        }
        by.forEach((k, v) -> {
            if (v.size() <= 3) { System.out.printf("   %-30s → %s%n", k, v); return; }
            Map<String, Long> c = v.stream().map(x -> x.replaceAll("\\(.*", "")).collect(Collectors.groupingBy(x -> x, LinkedHashMap::new, Collectors.counting()));
            System.out.printf("   %-30s → %d건: %s%n", k, v.size(), c);
        });
    }

    // =============== ③ TTSP — 점검 없는 구간 ===============
    static int countedLoop(int n) { int s = 0; for (int i = 0; i < n; i++) s += i * i ^ (s >>> 3); return s; }
    static void ttspChild(String kind) throws Exception {
        long[] src = new long[32 << 20], dst = new long[32 << 20];       // 256 MiB씩
        Thread w = new Thread(() -> {
            long s = 0;
            while (!stop) {
                switch (kind) {
                    case "arraycopy" -> System.arraycopy(src, 0, dst, 0, src.length);
                    case "chunkcopy" -> { for (int o = 0; o < src.length; o += 1 << 17) System.arraycopy(src, o, dst, o, 1 << 17); }   // 1 MiB씩
                    case "fill" -> Arrays.fill(dst, s);
                    case "alloc" -> { long[] t = new long[16 << 20]; s += t.length; }   // 128 MiB를 0으로 채우며 할당
                    case "loop" -> s += countedLoop(Integer.MAX_VALUE);
                    case "sleep" -> { try { Thread.sleep(1); } catch (InterruptedException e) { } }
                    default -> { }
                }
                s++;
            }
            sink = s;
        });
        w.start();
        Thread.sleep(1500);                                          // 데우기(반복문은 C2로)
        for (int k = 0; k < 20; k++) { ManagementFactory.getThreadMXBean().findDeadlockedThreads(); Thread.sleep(40); }
        stop = true;
        w.join();
    }
    static void ttsp() throws Exception {
        System.out.println("\n③ TTSP — 일하는 스레드 하나 + main이 40 ms마다 가벼운 세이프포인트(FindDeadlocks) 20번: '모이기' 시간");
        String[][] cfgs = { { "spin" }, { "sleep" }, { "loop" }, { "loop", "-XX:+UseSerialGC" }, { "arraycopy" }, { "chunkcopy" }, { "fill" }, { "alloc" } };
        String[] names = { "while (!stop) s++ (매번 점검)", "sleep(1) 반복", "int 반복문(G1, 1,000번마다 점검)", "int 반복문(Serial, 점검 없음)",
                "System.arraycopy 256 MiB", "같은 복사를 1 MiB씩 끊어서", "Arrays.fill 256 MiB", "new long[16M](128 MiB) 반복" };
        for (int k = 0; k < cfgs.length; k++) {
            List<String> args = new ArrayList<>(List.of("-Xmx1g", "-Xlog:safepoint"));
            if (cfgs[k].length > 1) args.add(cfgs[k][1]);
            args.addAll(List.of("SafepointLab", "ttsp", cfgs[k][0]));
            List<Long> reach = new ArrayList<>();
            for (String l : run(args.toArray(String[]::new))) {
                Matcher m = Pattern.compile("Safepoint \"FindDeadlocks\".*Reaching safepoint: (\\d+) ns").matcher(l);
                if (m.find()) reach.add(Long.parseLong(m.group(1)));
            }
            Collections.sort(reach);
            if (reach.isEmpty()) { System.out.printf("   %-32s 기록 없음%n", names[k]); continue; }
            System.out.printf("   %-32s 가운데 %9.3f ms · 최대 %8.3f ms  (%d번)%n", names[k], reach.get(reach.size() / 2) / 1e6, reach.get(reach.size() - 1) / 1e6, reach.size());
        }
    }

    // =============== ④ 반복문 점검의 비용 ===============
    static void costChild() {
        int[] x = new int[1 << 20];
        Arrays.setAll(x, i -> i);
        long s = 0;
        for (int r = 0; r < 300; r++) s += sumArr(x);
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 30; r++) { long t = System.nanoTime(); s += sumArr(x); best = Math.min(best, System.nanoTime() - t); }
        long bestLoop = Long.MAX_VALUE;
        for (int r = 0; r < 30; r++) s += countedLoop(1 << 20);
        for (int r = 0; r < 30; r++) { long t = System.nanoTime(); s += countedLoop(1 << 20); bestLoop = Math.min(bestLoop, System.nanoTime() - t); }
        sink = s;
        System.out.printf("RESULT %.0f %.0f%n", best / 1e3, bestLoop / 1e3);
    }
    static void pollCost() throws Exception {
        System.out.println("\n④ 반복문 점검의 비용 — 2^20번 도는 반복문 한 번 (µs, 30번 중 최소)");
        String[][] cfgs = { {}, { "-XX:-UseCountedLoopSafepoints" }, { "-XX:LoopStripMiningIter=0" } };
        String[] names = { "기본(1,000번마다 점검)", "점검 없음(-UseCountedLoopSafepoints)", "매 반복 점검(LoopStripMiningIter=0)" };
        for (int k = 0; k < cfgs.length; k++) {
            List<String> args = new ArrayList<>(List.of(cfgs[k]));
            args.addAll(List.of("SafepointLab", "cost"));
            String[] r = result(run(args.toArray(String[]::new))).split(" ");
            System.out.printf("   %-38s 배열 합 %5s µs · 산술 반복 %5s µs%n", names[k], r[0], r[1]);
        }
    }

    // =============== ⑤ 세이프포인트 편향 ===============
    static double heavy(double h, int i) {                          // 앞 결과에 기대는 나눗셈·제곱근 사슬(반복문 없음)
        h = Math.sqrt(h + i) / 1.0001 + 0.3;
        h = Math.sqrt(h + 2) / 1.0003 + 0.7;
        h = Math.sqrt(h + 3) / 1.0007 + 0.1;
        h = Math.sqrt(h + 5) / 1.0011 + 0.9;
        h = Math.sqrt(h + 7) / 1.0013 + 0.2;
        h = Math.sqrt(h + 11) / 1.0017 + 0.4;
        return h;
    }
    static long light(int i) { return i ^ 0x5bd1; }                   // 가벼운 계산
    static double outer(int n) {
        double h = 1;
        long t = 0;
        for (int i = 0; i < n; i++) {
            h = heavy(h, i);
            t += light(i);
        }
        return h + t;
    }
    static void biasChild() throws Exception {
        Thread w = new Thread(() -> { double s = 0; while (!stop) s += outer(1 << 20); sink = (long) s; }, "worker");
        w.start();
        Thread.sleep(500);
        Path f = Files.createTempFile("bias", ".jfr");
        Map<String, Integer> mine = new TreeMap<>();
        try (Recording r = new Recording()) {
            r.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(1));
            r.start();
            long end = System.nanoTime() + 2_000_000_000L;
            while (System.nanoTime() < end) {
                StackTraceElement[] st = w.getStackTrace();               // 핸드셰이크 = 점검 지점에서만 찍힘
                if (st.length > 0) mine.merge(st[0].getMethodName() + ":" + st[0].getLineNumber(), 1, Integer::sum);
                Thread.sleep(1);
            }
            r.stop();
            r.dump(f);
        }
        stop = true;
        w.join();
        Map<String, Integer> jfr = new TreeMap<>();
        for (RecordedEvent e : RecordingFile.readAllEvents(f)) {
            if (!e.getEventType().getName().equals("jdk.ExecutionSample")) continue;
            RecordedThread t = e.getThread("sampledThread");
            if (t == null || !"worker".equals(t.getJavaName()) || e.getStackTrace() == null) continue;
            RecordedFrame fr = e.getStackTrace().getFrames().get(0);
            jfr.merge(fr.getMethod().getName() + ":" + fr.getLineNumber(), 1, Integer::sum);
        }
        Files.delete(f);
        System.out.println("RESULT mine=" + top(mine) + " | jfr=" + top(jfr));
    }
    static String top(Map<String, Integer> m) {
        int total = m.values().stream().mapToInt(Integer::intValue).sum();
        Map<String, Integer> byMethod = new TreeMap<>();
        m.forEach((k, v) -> byMethod.merge(k.split(":")[0], v, Integer::sum));
        return total + "개 " + byMethod.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(e -> String.format("%s %.0f%%", e.getKey(), 100.0 * e.getValue() / total)).collect(Collectors.joining(", "))
                + " / 줄: " + m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(4)
                .map(e -> String.format("%s %.0f%%", e.getKey(), 100.0 * e.getValue() / total)).collect(Collectors.joining(", "));
    }
    static void bias() throws Exception {
        System.out.println("\n⑤ 세이프포인트 편향 — outer(){ h = heavy(h, i); t += light(i); }를 도는 스레드를 2초 동안 표본 추출");
        for (String[] cfg : new String[][] { {}, { "-XX:+UnlockDiagnosticVMOptions", "-XX:+DebugNonSafepoints" } }) {
            List<String> args = new ArrayList<>(List.of(cfg));
            args.addAll(List.of("SafepointLab", "bias"));
            String[] r = result(run(args.toArray(String[]::new))).split(" \\| ");
            System.out.println("   [" + (cfg.length == 0 ? "기본" : "-XX:+DebugNonSafepoints") + "]");
            System.out.println("     getStackTrace() 1 ms마다: " + r[0].substring(5));
            System.out.println("     JFR jdk.ExecutionSample 1 ms: " + r[1].substring(4));
        }
    }

    // =============== ⑥ 한가한 JVM ===============
    static void idle() throws Exception {
        System.out.println("\n⑥ 3초 동안 sleep만 하는 JVM의 세이프포인트 수");
        for (String[] cfg : new String[][] { {}, { "-XX:+UnlockDiagnosticVMOptions", "-XX:GuaranteedSafepointInterval=1000" } }) {
            List<String> args = new ArrayList<>(List.of(cfg));
            args.addAll(List.of("-Xlog:safepoint", "SafepointLab", "idle"));
            List<String> out = run(args.toArray(String[]::new));
            List<String> sps = out.stream().filter(l -> l.contains("Safepoint \"")).map(l -> l.replaceAll(".*Safepoint \"(\\w+)\".*", "$1")).toList();
            System.out.printf("   %-52s %d번 %s%n", cfg.length == 0 ? "기본(GuaranteedSafepointInterval=" + flag(cfg, "GuaranteedSafepointInterval") + ")" : String.join(" ", cfg), sps.size(), sps);
        }
    }
}

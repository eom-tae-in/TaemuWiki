import java.io.*;
import java.lang.management.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import jdk.jfr.consumer.*;

/**
 * 17-05 JIT 관찰하기 — PrintCompilation 열 읽기, PrintInlining 이유 분포, CompileCommand, jcmd Compiler.*,
 * JFR 컴파일 이벤트, LogCompilation(JITWatch 입력), hsdis 없이 기계어 보기(objdump), 관찰 도구의 비용을 재요.
 *   javac -d out JitObserve.java && java -Dstdout.encoding=UTF-8 -cp out JitObserve
 */
public class JitObserve {
    static String bin(String tool) { return Path.of(System.getProperty("java.home"), "bin", tool).toString(); }
    static List<String> cmd(String... args) {
        List<String> c = new ArrayList<>(List.of(bin("java"), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        c.addAll(List.of(args));
        return c;
    }
    static List<String> run(String... args) throws Exception { return exec(cmd(args)); }
    static List<String> exec(List<String> c) throws Exception {
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static String result(List<String> out) {   // 진단 출력과 줄이 섞여도 찾을 수 있게
        return out.stream().map(l -> Pattern.compile("RESULT ([0-9.]+)").matcher(l)).filter(Matcher::find).findFirst().map(m -> m.group(1)).orElse("?");
    }
    static final String DIAG = "-XX:+UnlockDiagnosticVMOptions";
    static volatile long sink;

    public static void main(String[] a) throws Throwable {
        if (a.length > 0) { child(a); return; }
        printCompilation();
        printInlining();
        compileCommand();
        jcmd();
        jfr();
        logCompilation();
        assembly();
        overhead();
    }

    static void child(String[] a) throws Throwable {
        switch (a[0]) {
            case "work" -> { long t = System.nanoTime(); work(); System.out.printf("RESULT %.0f%n", (System.nanoTime() - t) / 1e6); }
            case "hello" -> System.out.println("hello");
            case "time" -> timeChild();
            case "serve" -> { work(); System.out.println("READY"); System.out.flush(); Thread.sleep(4000); }
            case "plainOnly" -> { long s = 0; for (int r = 0; r < 200; r++) for (int i = 0; i < 100_000; i++) s += plainCall(i); sink = s; }
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // =============== 관찰 대상 작업 ===============
    static int plain(int x) { return x * 3 + 1; }
    static synchronized int locked(int x) { return x + 1; }
    static int guarded(int x) { try { return 100 / (x & 7); } catch (ArithmeticException e) { return -1; } }
    static long hotLoop() { long s = 0; for (int i = 0; i < 3_000_000; i++) s += plain(i) + locked(i) + guarded(i); return s; }
    static int plainCall(int x) { return plain(x); }
    record Order(String id, String item, int qty, int price) {}
    static long app(int round) {
        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < 20_000; i++) orders.add(new Order("o" + i, "item" + (i % 97), i % 5 + 1, (i * 31) % 1000));
        Map<String, Integer> byItem = new HashMap<>();
        for (Order o : orders) byItem.merge(o.item(), o.qty() * o.price(), Integer::sum);
        List<String> top = byItem.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5).map(Map.Entry::getKey).toList();
        String report = String.format("%d %s %,d", round, top, orders.stream().mapToLong(o -> (long) o.qty() * o.price()).sum());
        return report.length() + orders.stream().filter(o -> o.qty() > 2).count();
    }
    static void work() {
        long s = hotLoop();
        for (int r = 0; r < 40; r++) s += app(r);
        sink = s;
    }

    // =============== ① PrintCompilation ===============
    static void printCompilation() throws Exception {
        System.out.println("① -XX:+PrintCompilation — 열 읽기 (작업: 뜨거운 반복문 + 주문 집계 40번)");
        List<String> out = run("-XX:+PrintCompilation", "JitObserve", "work");
        List<String> mine = out.stream().filter(l -> l.contains("JitObserve::")).toList();
        for (String w : new String[] { "3       JitObserve::plain ", "4       JitObserve::plain ", "JitObserve::locked", "JitObserve::guarded", "JitObserve::hotLoop @", "JitObserve::plain (6 bytes)   made not entrant" })
            mine.stream().filter(l -> l.contains(w)).findFirst().ifPresent(l -> System.out.println("   " + l));
        out.stream().filter(l -> l.matches("\\s*\\d+\\s+\\d+\\s+n\\s.*")).findFirst().ifPresent(l -> System.out.println("   " + l));
        run("-XX:+PrintCompilation", "-Xbatch", "JitObserve", "work").stream().filter(l -> l.contains("JitObserve::plain ")).findFirst().ifPresent(l -> System.out.println("   -Xbatch: " + l));
        long lv = out.stream().filter(l -> l.matches("\\s*\\d+\\s+\\d+.*")).count();
        Map<String, Long> levels = out.stream().filter(l -> l.matches("\\s*\\d+\\s+\\d+\\s+[%sbn! ]*\\s[0-4]\\s.*") && !l.contains("made not entrant"))
                .map(l -> l.replaceAll("^\\s*\\d+\\s+\\d+\\s+[%sbn! ]*?\\s*([0-4])\\s.*", "L$1")).collect(Collectors.groupingBy(x -> x, TreeMap::new, Collectors.counting()));
        System.out.printf("   이 작업의 PrintCompilation 줄 수 %,d (단계별 컴파일 %s, 버림 %d) · JitObserve 자기 메서드 %d줄 · hello world %d줄%n", lv, levels,
                out.stream().filter(l -> l.contains("made not entrant")).count(), mine.size(),
                run("-XX:+PrintCompilation", "JitObserve", "hello").stream().filter(l -> l.matches("\\s*\\d+\\s+\\d+.*")).count());
        System.out.println("   -Xlog:jit+compilation=debug (같은 내용, 통합 로깅 형식):");
        run("-Xlog:jit+compilation=debug", "JitObserve", "work").stream().filter(l -> l.contains("JitObserve::plain ")).limit(2).forEach(l -> System.out.println("     " + l));
    }

    // =============== ② PrintInlining ===============
    static void printInlining() throws Exception {
        System.out.println("\n② -XX:+PrintInlining — 같은 작업에서 인라인 판단의 이유별 개수 (C1·C2 합계)");
        List<String> out = run(DIAG, "-XX:+PrintInlining", "JitObserve", "work");
        Pattern p = Pattern.compile("^\\s*@ \\d+\\s+\\S+ \\((\\d+|native) bytes\\)\\s+(.*)$");
        Map<String, Long> why = new TreeMap<>();
        long total = 0;
        for (String l : out) {
            Matcher m = p.matcher(l);
            if (!m.find()) continue;
            String r = m.group(2).replaceAll("\\s+callee changed.*", "").replaceAll("\\s*\\\\->.*", "").replaceAll("\\s+", " ").trim();
            r = r.replaceAll("\\(intrinsic.*\\)", "(intrinsic)");
            why.merge(r.isEmpty() ? "(빈칸 = C1 인라인)" : r, 1L, Long::sum);
            total++;
        }
        System.out.printf("   전체 %,d개%n", total);
        why.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(12)
                .forEach(e -> System.out.printf("   %6d  %s%n", e.getValue(), e.getKey()));
        System.out.println("   예: hotLoop 안의 호출들");
        out.stream().filter(l -> l.matches("\\s*@ \\d+\\s+JitObserve::(plain|locked|guarded).*")).map(l -> l.replaceAll("\\s+", " ").trim()).distinct().limit(5)
                .forEach(l -> System.out.println("     " + l));
    }

    // =============== ③ CompileCommand ===============
    static void timeChild() {
        long s = 0;
        for (int r = 0; r < 30; r++) for (int i = 0; i < 1_000_000; i++) s += plainCall(i);
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 10; r++) {
            long t = System.nanoTime();
            for (int i = 0; i < 1_000_000; i++) s += plainCall(i);
            best = Math.min(best, System.nanoTime() - t);
        }
        sink = s;
        System.out.printf("RESULT %.2f%n", best / 1e6);
    }
    static void compileCommand() throws Exception {
        System.out.println("\n③ -XX:CompileCommand — plainCall(i) → plain(i)를 100만 번 (ms, 10번 중 최소)");
        String[][] cfgs = { {}, { "-XX:CompileCommand=dontinline,JitObserve::plain" }, { "-XX:CompileCommand=exclude,JitObserve::plain" },
                { "-XX:CompileCommand=exclude,JitObserve::plain*" } };
        String[] names = { "기본", "dontinline plain", "exclude plain", "exclude plain*(plainCall도)" };
        for (int k = 0; k < cfgs.length; k++) {
            List<String> args = new ArrayList<>(List.of(cfgs[k]));
            args.addAll(List.of("JitObserve", "time"));
            List<String> out = run(args.toArray(String[]::new));
            String echo = out.stream().filter(l -> l.startsWith("CompileCommand:")).findFirst().map(l -> " · " + l).orElse("");
            System.out.printf("   %-28s %7s ms%s%n", names[k], result(out), echo);
        }
        System.out.println("   -XX:CompileCommand=help 의 옵션 목록:");
        System.out.println("     " + run("-XX:CompileCommand=help").stream().filter(l -> l.matches("    \\w+ \\((bool|intx|uintx|ccstr|ccstrlist|double)\\)")).map(String::trim).collect(Collectors.joining(", ")));
    }

    // =============== ④ jcmd ===============
    static void jcmd() throws Exception {
        System.out.println("\n④ jcmd <pid> Compiler.* — 실행 중인 JVM에 물어보기");
        Process p = new ProcessBuilder(cmd("JitObserve", "serve")).redirectErrorStream(true).start();
        BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
        String line;
        while ((line = r.readLine()) != null && !line.equals("READY")) { }
        String pid = String.valueOf(p.pid());
        List<String> q = exec(List.of(bin("jcmd"), pid, "Compiler.queue"));
        System.out.println("   Compiler.queue: " + q.stream().skip(1).filter(l -> !l.isBlank()).map(String::trim).collect(Collectors.joining(" / ")));
        List<String> cl = exec(List.of(bin("jcmd"), pid, "Compiler.codelist")).stream().filter(l -> l.matches("\\d+ \\d \\d .*")).toList();
        Map<String, Long> byLevel = cl.stream().collect(Collectors.groupingBy(l -> "L" + l.split(" ")[1] + (l.split(" ")[2].equals("0") ? "" : "(버림)"), TreeMap::new, Collectors.counting()));
        System.out.printf("   Compiler.codelist: 컴파일된 코드 %d개 %s%n", cl.size(), byLevel);
        cl.stream().filter(l -> l.contains("JitObserve.plain(")).forEach(l -> System.out.println("     " + l.replaceAll(" \\[0x.*", " [주소…]")));
        exec(List.of(bin("jcmd"), pid, "Compiler.codecache")).stream().filter(l -> l.startsWith("CodeHeap") || l.startsWith("CodeCache") || l.contains("total_blobs") || l.startsWith("Compilation"))
                .forEach(l -> System.out.println("     " + l.trim()));
        System.out.printf("   Compiler.CodeHeap_Analytics: %,d줄 (코드 힙의 조각 지도·크기 분포)%n", exec(List.of(bin("jcmd"), pid, "Compiler.CodeHeap_Analytics")).size());
        exec(List.of(bin("jcmd"), pid, "Compiler.perfmap"));
        Path map = Path.of("/tmp/perf-" + pid + ".map");
        if (Files.exists(map)) {
            List<String> m = Files.readAllLines(map);
            System.out.printf("   Compiler.perfmap: %s 에 %,d줄 — 예: %s%n", map, m.size(), m.stream().filter(l -> l.contains("JitObserve.plain")).findFirst().orElse(m.get(0)));
            Files.delete(map);
        }
        p.destroy();
    }

    // =============== ⑤ JFR ===============
    static void jfr() throws Exception {
        System.out.println("\n⑤ JFR — 같은 작업을 기록하고 컴파일 관련 이벤트를 집계");
        Path f = Files.createTempFile("jit", ".jfr");
        run("-XX:StartFlightRecording=filename=" + f + ",settings=profile,jdk.CompilerInlining#enabled=true,jdk.Compilation#threshold=0ms", "JitObserve", "work");
        List<RecordedEvent> ev = RecordingFile.readAllEvents(f);
        Map<String, Long> types = ev.stream().filter(e -> e.getEventType().getName().matches("jdk\\.(Compil|Deopt|CodeCache|CodeSweeper|JITRestart).*"))
                .collect(Collectors.groupingBy(e -> e.getEventType().getName(), TreeMap::new, Collectors.counting()));
        System.out.println("   이벤트 수: " + types);
        List<RecordedEvent> comp = ev.stream().filter(e -> e.getEventType().getName().equals("jdk.Compilation")).toList();
        if (!comp.isEmpty()) {
            System.out.printf("   jdk.Compilation(문턱 0 ms로 모두 기록): %,d건 · 가장 오래 걸린 컴파일:%n", comp.size());
            comp.stream().sorted(Comparator.comparing((RecordedEvent e) -> e.getDuration()).reversed()).limit(3)
                    .forEach(e -> System.out.printf("     %6.1f ms  L%d%s %s.%s (기계어 %,d바이트, 인라인한 바이트코드 %,d바이트)%n", e.getDuration().toNanos() / 1e6, e.getInt("compileLevel"),
                            e.getBoolean("isOsr") ? " OSR" : "", e.getString("method.type.name"), e.getString("method.name"), e.getLong("codeSize"), e.getLong("inlinedBytes")));
            Map<String, double[]> lv = new TreeMap<>();
            for (RecordedEvent e : comp) { double[] d = lv.computeIfAbsent("L" + e.getInt("compileLevel"), k -> new double[2]); d[0]++; d[1] += e.getDuration().toNanos() / 1e6; }
            lv.forEach((k, d) -> System.out.printf("     %s: %,d건 · 합계 %.0f ms · 평균 %.2f ms%n", k, (long) d[0], d[1], d[1] / d[0]));
        }
        List<RecordedEvent> inl = ev.stream().filter(e -> e.getEventType().getName().equals("jdk.CompilerInlining")).toList();
        long ok = inl.stream().filter(e -> e.getBoolean("succeeded")).count();
        System.out.printf("   jdk.CompilerInlining: %,d건 (성공 %,d · 실패 %,d) — 실패 이유 상위:%n", inl.size(), ok, inl.size() - ok);
        inl.stream().filter(e -> !e.getBoolean("succeeded")).collect(Collectors.groupingBy(e -> e.getString("message"), Collectors.counting()))
                .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(5).forEach(e -> System.out.printf("     %5d  %s%n", e.getValue(), e.getKey()));
        ev.stream().filter(e -> e.getEventType().getName().equals("jdk.Deoptimization")).collect(Collectors.groupingBy(e -> e.getString("reason"), TreeMap::new, Collectors.counting()))
                .forEach((k, v) -> System.out.printf("   jdk.Deoptimization %s: %d%n", k, v));
        ev.stream().filter(e -> e.getEventType().getName().equals("jdk.CompilerStatistics")).reduce((x, y) -> y).ifPresent(e ->
                System.out.printf("   jdk.CompilerStatistics(마지막): 컴파일 %d · OSR %d · 포기 %d · 무효화 %d · 컴파일 시간 합계 %.0f ms · 가장 긴 것 %.1f ms · 기계어 %,d바이트%n",
                        e.getInt("compileCount"), e.getInt("osrCompileCount"), e.getInt("bailoutCount"), e.getInt("invalidatedCount"),
                        e.getDuration("totalTimeSpent").toNanos() / 1e6, e.getDuration("peakTimeSpent").toNanos() / 1e6, e.getLong("nmethodCodeSize")));
        Files.delete(f);
    }

    // =============== ⑥ LogCompilation ===============
    static void logCompilation() throws Exception {
        System.out.println("\n⑥ -XX:+LogCompilation — JITWatch가 읽는 XML 로그");
        Path f = Files.createTempFile("comp", ".log");
        run(DIAG, "-XX:+LogCompilation", "-XX:LogFile=" + f, "JitObserve", "work");
        String x = Files.readString(f);
        System.out.printf("   파일 크기 %,d KiB · 줄 %,d%n", Files.size(f) / 1024, x.lines().count());
        for (String tag : new String[] { "<task ", "<nmethod ", "<inline_fail ", "<inline_success", "<uncommon_trap ", "<make_not_entrant " })
            System.out.printf("   %-20s %,7d%n", tag.trim(), Pattern.compile(Pattern.quote(tag)).matcher(x).results().count());
        x.lines().filter(l -> l.startsWith("<task ") && l.contains("JitObserve plain")).findFirst().ifPresent(l -> System.out.println("   예: " + (l.length() > 160 ? l.substring(0, 160) + "…" : l)));
        Files.delete(f);
    }

    // =============== ⑦ 기계어 보기 ===============
    static void assembly() throws Exception {
        System.out.println("\n⑦ 기계어 보기 — hsdis 없이 -XX:CompileCommand=print를 쓰면 바이트만 나옴 → objdump로 풀기");
        List<String> out = run("-XX:CompileCommand=print,JitObserve::plainCall", "JitObserve", "plainOnly");
        out.stream().filter(l -> l.contains("hsdis")).limit(1).forEach(l -> System.out.println("   " + l));
        // C2(4단계) 블록의 [Verified Entry Point]부터 바이트 모으기
        int start = -1;
        for (int i = 0; i < out.size(); i++) if (out.get(i).startsWith("Compiled method (c2)") && out.get(i).contains("JitObserve::plainCall")) start = i;
        if (start < 0) { System.out.println("   C2 블록을 못 찾음"); return; }
        System.out.println("   " + out.get(start).replaceAll("\\s+", " "));
        StringBuilder hex = new StringBuilder();
        long base = -1;
        boolean verified = false;
        for (int i = start + 1; i < out.size(); i++) {
            String l = out.get(i);
            if (l.startsWith("Compiled method") || l.startsWith("[Exception Handler]") || l.startsWith("[Stub Code]")) break;
            if (l.startsWith("[Verified Entry Point]")) { verified = true; continue; }
            Matcher m = Pattern.compile("^\\s*0x([0-9a-f]+): ((?:[0-9a-f]{2,4}\\s*\\|?\\s*)+)$").matcher(l);
            if (verified && m.find()) {
                if (base < 0) base = Long.parseUnsignedLong(m.group(1), 16);
                hex.append(m.group(2).replaceAll("[|\\s]", ""));
            }
        }
        byte[] code = HexFormat.of().parseHex(hex.toString());
        Path bin = Files.createTempFile("plain", ".bin");
        Files.write(bin, code);
        List<String> dis = exec(List.of("objdump", "-D", "-b", "binary", "-m", "i386:x86-64", "-M", "intel", "--adjust-vma=0", bin.toString()));
        System.out.printf("   Verified Entry Point부터 %d바이트를 objdump로:%n", code.length);
        dis.stream().filter(l -> l.matches("\\s+[0-9a-f]+:\\s.*")).limit(16).forEach(l -> System.out.println("     " + l.replaceAll("\\t", "  ").replaceAll("\\s+$", "")));
        Files.delete(bin);
    }

    // =============== ⑧ 관찰 도구의 비용 ===============
    static void overhead() throws Exception {
        System.out.println("\n⑧ 관찰 도구를 켠 채 같은 작업 (ms, 3번 중 중앙값)");
        String[][] cfgs = { {}, { "-XX:+PrintCompilation" }, { DIAG, "-XX:+PrintInlining" }, { DIAG, "-XX:+LogCompilation", "-XX:LogFile=/dev/null" },
                { "-XX:StartFlightRecording=filename=/dev/null,settings=profile" }, { "-Xint" } };
        String[] names = { "기본", "PrintCompilation", "PrintInlining", "LogCompilation", "JFR profile", "(참고) -Xint" };
        for (int k = 0; k < cfgs.length; k++) {
            List<Double> t = new ArrayList<>();
            int reps = k == cfgs.length - 1 ? 1 : 3;
            for (int r = 0; r < reps; r++) {
                List<String> args = new ArrayList<>(List.of(cfgs[k]));
                args.addAll(List.of("JitObserve", "work"));
                String ms = "?";   // 진단 출력이 결과 줄 한가운데 끼어들면 숫자를 못 읽으니 다시 돌려요
                while (ms.equals("?")) ms = result(run(args.toArray(String[]::new)));
                t.add(Double.parseDouble(ms));
            }
            Collections.sort(t);
            System.out.printf("   %-18s %6.0f ms%n", names[k], t.get(t.size() / 2));
        }
    }
}

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 28-06 꼬리 질문 시나리오 실습. 꼬리 질문 한 단계마다 답을 받쳐 줄 실험이에요.
 * 실행: java -Dstdout.encoding=UTF-8 TailLab.java   (약 30초, work/는 끝나면 지워요)
 */
public class TailLab {
    static final Path WORK = Path.of("work");
    static final Path CLASSES = WORK.resolve("classes");
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args); return; }
        deleteWork();
        Files.createDirectories(CLASSES);
        StringWriter err = new StringWriter();
        int rc = java.util.spi.ToolProvider.findFirst("javac").orElseThrow()
                .run(new PrintWriter(err), new PrintWriter(err), "-d", CLASSES.toString(), "TailLab.java");
        if (rc != 0) throw new IllegalStateException(err.toString());
        try {
            hashMapLadder();
            volatileLadder();
            gcLadder();
        } finally {
            deleteWork();
        }
    }

    // ═════════════ 시나리오 A: "HashMap 설명해 보세요" ═════════════
    static void hashMapLadder() throws Exception {
        System.out.println("A. HashMap — 꼬리 질문 다섯 단계");

        // A1 왜 hash()에서 위 16비트를 섞나
        Set<Integer> raw = new HashSet<>(), spread = new HashSet<>();
        for (int i = 0; i < 16; i++) {
            int h = i * 65_536;                       // 아래 16비트가 모두 0인 해시
            raw.add(h & 15);
            spread.add((h ^ (h >>> 16)) & 15);
        }
        System.out.printf("  A1 해시가 위 비트만 다른 키 16개를 표 크기 16에: 그대로 쓰면 칸 %d개 · h ^ (h >>> 16)로 섞으면 칸 %d개%n", raw.size(), spread.size());

        // A2 크기 조정: 표가 실제로 몇 번 커지나(자식 JVM에서 table 필드를 엿봐요)
        Run r = runChild(List.of("--add-opens", "java.base/java.util=ALL-UNNAMED"), "resize");
        r.out.forEach(l -> System.out.println("  A2 " + l));
        long dflt = best(() -> { Map<Integer, Integer> m = new HashMap<>(); for (int i = 0; i < 1_000_000; i++) m.put(i, i); return m.size(); });
        long sized = best(() -> { Map<Integer, Integer> m = HashMap.newHashMap(1_000_000); for (int i = 0; i < 1_000_000; i++) m.put(i, i); return m.size(); });
        System.out.printf("  A2 100만 개 넣기(5번 중 최소): new HashMap<>() %d ms · HashMap.newHashMap(1_000_000) %d ms%n", dflt, sized);

        // A3 충돌: 트리화는 키가 Comparable일 때만 제 몫을 해요
        List<String> same = new ArrayList<>(List.of(""));
        for (int k = 0; k < 12; k++) {
            List<String> next = new ArrayList<>();
            for (String s : same) { next.add(s + "Aa"); next.add(s + "BB"); }
            same = next;
        }
        Set<Integer> hashes = same.stream().map(String::hashCode).collect(Collectors.toSet());
        Map<String, Integer> collide = new HashMap<>();
        for (String s : same) collide.put(s, 1);
        Map<BadKey, Integer> bad = new HashMap<>();
        for (int i = 0; i < same.size(); i++) bad.put(new BadKey(i), 1);
        Map<Integer, Integer> good = new HashMap<>();
        for (int i = 0; i < same.size(); i++) good.put(i, 1);
        List<String> sameF = same;
        long tGood = bestNs(() -> { int c = 0; for (int i = 0; i < sameF.size(); i++) c += good.get(i); return c; });
        long tStr = bestNs(() -> { int c = 0; for (String s : sameF) c += collide.get(s); return c; });
        long tBad = bestNs(() -> { int c = 0; for (int i = 0; i < sameF.size(); i++) c += bad.get(new BadKey(i)); return c; });
        System.out.printf("  A3 키 %,d개 모두 같은 해시(서로 다른 해시 %d개)일 때 전부 한 번씩 찾기: 정상 Integer %,d µs · 충돌 String(Comparable) %,d µs · 충돌 + Comparable 아님 %,d µs%n",
                same.size(), hashes.size(), tGood / 1000, tStr / 1000, tBad / 1000);

        // A4 여러 스레드가 HashMap에 동시에 넣으면
        List<String> res = new ArrayList<>();
        for (int run = 0; run < 3; run++) {
            Map<Integer, Integer> m = new HashMap<>();
            AtomicInteger errors = new AtomicInteger();
            Thread a = Thread.ofPlatform().start(() -> fill(m, 0, errors)), b = Thread.ofPlatform().start(() -> fill(m, 100_000, errors));
            a.join(); b.join();
            res.add("size " + m.size() + (errors.get() > 0 ? "(예외 " + errors.get() + ")" : ""));
        }
        Map<Integer, Integer> chm = new ConcurrentHashMap<>();
        Thread a = Thread.ofPlatform().start(() -> fill(chm, 0, new AtomicInteger())), b = Thread.ofPlatform().start(() -> fill(chm, 100_000, new AtomicInteger()));
        a.join(); b.join();
        System.out.printf("  A4 두 스레드가 서로 다른 키 10만 개씩 넣기(기대 200000): HashMap %s · ConcurrentHashMap size %d%n", res, chm.size());

        // A5 computeIfAbsent 안에서 같은 맵을 또 고치면
        String r1, r2;
        try {
            Map<String, Integer> hm = new HashMap<>();
            hm.computeIfAbsent("Aa", k -> hm.computeIfAbsent("BB", k2 -> 2) + 1);
            r1 = "성공 " + hm;
        } catch (RuntimeException e) { r1 = e.getClass().getSimpleName(); }
        try {
            Map<String, Integer> cm = new ConcurrentHashMap<>();
            cm.computeIfAbsent("Aa", k -> cm.computeIfAbsent("BB", k2 -> 2) + 1);
            r2 = "성공 " + cm;
        } catch (RuntimeException e) { r2 = e.getClass().getSimpleName() + ": " + e.getMessage(); }
        System.out.printf("  A5 computeIfAbsent(\"Aa\", …안에서 computeIfAbsent(\"BB\", …)) — 두 키는 해시가 같아요: HashMap → %s · ConcurrentHashMap → %s%n", r1, r2);
    }

    record BadKey(int id) {
        @Override public int hashCode() { return 42; }                 // 모두 같은 해시, Comparable도 아님
    }

    static void fill(Map<Integer, Integer> m, int from, AtomicInteger errors) {
        for (int i = from; i < from + 100_000; i++) {
            try { m.put(i, i); } catch (RuntimeException e) { errors.incrementAndGet(); }
        }
    }

    // ═════════════ 시나리오 B: "volatile이 뭔가요" ═════════════
    static void volatileLadder() throws Exception {
        System.out.println("B. volatile — 꼬리 질문 다섯 단계");
        for (List<String> opts : List.of(List.<String>of(), List.of("-Xint"))) {
            for (String mode : List.of("plain", "volatile")) {
                Run r = runChild(opts, "flag", mode);
                System.out.printf("  B1 %-8s 깃발, %-6s : %s%n", mode, opts.isEmpty() ? "JIT" : "-Xint", String.join(" ", r.out));
            }
        }
        Run cnt = runChild(List.of(), "count");
        cnt.out.forEach(l -> System.out.println("  B2 " + l));
        Run fs = runChild(List.of(), "falseshare");
        fs.out.forEach(l -> System.out.println("  B3 " + l));
    }

    static boolean plainStop;
    static volatile boolean volatileStop;
    static volatile int vcount;

    static final class Shared { volatile long a; volatile long b; }

    static final class Padded {
        volatile long a;
        long p1, p2, p3, p4, p5, p6, p7, p8;      // 캐시 줄(보통 64바이트)을 벌려 놓기
        volatile long b;
    }

    // ═════════════ 시나리오 C: "GC 설명해 보세요" ═════════════
    static void gcLadder() throws Exception {
        System.out.println("C. GC — 꼬리 질문 세 단계 (G1, -Xmx128m, -Xlog:gc)");
        for (String mode : List.of("young", "leak")) {
            Run r = runChild(List.of("-Xmx128m", "-XX:+UseG1GC", "-Xlog:gc:file=work/gc-" + mode + ".log"), "alloc", mode);
            List<String> log = Files.readAllLines(WORK.resolve("gc-" + mode + ".log"));
            long young = log.stream().filter(l -> l.contains("Pause Young")).count();
            long mixed = log.stream().filter(l -> l.contains("(Mixed)")).count();
            long full = log.stream().filter(l -> l.contains("Pause Full")).count();
            long conc = log.stream().filter(l -> l.contains("Concurrent Mark Cycle") && !l.contains("ms")).count();
            double maxPause = log.stream().filter(l -> l.contains("Pause") && l.endsWith("ms"))
                    .mapToDouble(l -> Double.parseDouble(l.substring(l.lastIndexOf(' ') + 1, l.length() - 2))).max().orElse(0);
            double sumPause = log.stream().filter(l -> l.contains("Pause") && l.endsWith("ms"))
                    .mapToDouble(l -> Double.parseDouble(l.substring(l.lastIndexOf(' ') + 1, l.length() - 2))).sum();
            System.out.printf("  C%s %s: %s · Young %d번(Mixed %d) · 동시 표시 %d번 · Full %d번 · 멈춤 합 %.0f ms · 최대 %.1f ms%n",
                    mode.equals("young") ? "1" : "2", mode.equals("young") ? "짧게 사는 객체만 1.5 GB" : "조금씩 쌓이는 누수", String.join(" ", r.out), young, mixed, conc, full, sumPause, maxPause);
        }
    }

    // ═════════════ 자식 JVM 쪽 ═════════════
    static void child(String[] args) throws Exception {
        switch (args[0]) {
            case "resize" -> {
                Field f = HashMap.class.getDeclaredField("table");
                f.setAccessible(true);
                Map<Integer, Integer> m = new HashMap<>();
                int last = -1, resizes = 0;
                List<String> steps = new ArrayList<>();
                for (int i = 1; i <= 1_000_000; i++) {
                    m.put(i, i);
                    int len = ((Object[]) f.get(m)).length;
                    if (len != last) {
                        if (last > 0) resizes++;
                        if (steps.size() < 4 || len >= 1 << 20) steps.add(String.format("%d개째 → 표 %,d", i, len));
                        last = len;
                    }
                }
                Map<Integer, Integer> pre = HashMap.newHashMap(1_000_000);
                pre.put(0, 0);
                int preLen = ((Object[]) f.get(pre)).length;
                for (int i = 1; i < 1_000_000; i++) pre.put(i, i);
                System.out.printf("new HashMap<>()에 100만 개: 표가 커진 횟수 %d번 (%s …)%n", resizes, String.join(", ", steps.subList(0, 4)));
                System.out.printf("   끝 무렵: %s · newHashMap(1_000_000)은 처음부터 표 %,d, 끝까지 %,d%n",
                        String.join(", ", steps.subList(4, steps.size())), preLen, ((Object[]) f.get(pre)).length);
            }
            case "flag" -> {
                boolean vol = args[1].equals("volatile");
                long[] spins = {0};
                Thread t = new Thread(() -> {
                    if (vol) { while (!volatileStop) spins[0]++; }
                    else { while (!plainStop) spins[0]++; }
                });
                t.setDaemon(true);
                t.start();
                Thread.sleep(300);
                long set = System.nanoTime();
                if (vol) volatileStop = true; else plainStop = true;
                t.join(1000);
                System.out.println(t.isAlive() ? "1초 기다려도 안 멈춤(바뀐 값을 못 봄)" : "멈춤 " + (System.nanoTime() - set) / 1_000_000 + " ms 만에");
                System.exit(0);
            }
            case "count" -> {
                AtomicInteger atomic = new AtomicInteger();
                List<Integer> lost = new ArrayList<>();
                for (int run = 0; run < 3; run++) {
                    vcount = 0;
                    Runnable inc = () -> { for (int i = 0; i < 1_000_000; i++) vcount++; };
                    Thread a = new Thread(inc), b = new Thread(inc);
                    a.start(); b.start(); a.join(); b.join();
                    lost.add(vcount);
                }
                Runnable inc2 = () -> { for (int i = 0; i < 1_000_000; i++) atomic.incrementAndGet(); };
                Thread a = new Thread(inc2), b = new Thread(inc2);
                a.start(); b.start(); a.join(); b.join();
                System.out.printf("volatile int에 두 스레드가 100만 번씩 ++ (기대 2000000): %s · AtomicInteger %d%n", lost, atomic.get());
            }
            case "falseshare" -> {
                List<Long> sh = new ArrayList<>(), pd = new ArrayList<>();
                for (int run = 0; run < 3; run++) {
                    Shared s = new Shared();
                    sh.add(twoWriters(() -> { for (int i = 0; i < 20_000_000; i++) s.a++; }, () -> { for (int i = 0; i < 20_000_000; i++) s.b++; }));
                    Padded p = new Padded();
                    pd.add(twoWriters(() -> { for (int i = 0; i < 20_000_000; i++) p.a++; }, () -> { for (int i = 0; i < 20_000_000; i++) p.b++; }));
                }
                System.out.printf("두 스레드가 각자 다른 volatile long을 2천만 번씩 ++: 붙어 있는 두 필드 %s ms · 64바이트 떨어진 두 필드 %s ms%n", sh, pd);
            }
            case "alloc" -> {
                long t = System.nanoTime();
                if (args[1].equals("young")) {
                    byte[][] ring = new byte[16][];
                    for (int i = 0; i < 1_500_000; i++) ring[i & 15] = new byte[1024];   // 1.5 GB, 최근 16개만 살아 있고 나머지는 곧 쓰레기
                    System.out.print("끝까지 " + (System.nanoTime() - t) / 1_000_000 + " ms");
                    if (ring[3].length == 1) System.out.print("");
                } else {
                    List<byte[]> keep = new ArrayList<>();
                    try {
                        for (int i = 0; ; i++) {
                            byte[] b = new byte[1024];
                            if (i % 4 == 0) keep.add(b);              // 넷 중 하나는 영영 붙잡아 둠
                        }
                    } catch (OutOfMemoryError e) {
                        int n = keep.size();
                        keep = null;
                        System.out.print("OutOfMemoryError(" + e.getMessage() + ") 쌓은 것 " + n / 1024 + " MB · " + (System.nanoTime() - t) / 1_000_000 + " ms");
                    }
                }
            }
            default -> throw new IllegalArgumentException(args[0]);
        }
    }

    static long twoWriters(Runnable r1, Runnable r2) throws InterruptedException {
        Thread a = new Thread(r1), b = new Thread(r2);
        long t = System.nanoTime();
        a.start(); b.start(); a.join(); b.join();
        return (System.nanoTime() - t) / 1_000_000;
    }

    // ═════════════ 도구 ═════════════
    record Run(int code, List<String> out) {}

    static Run runChild(List<String> jvm, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8"));
        cmd.addAll(jvm);
        cmd.addAll(List.of("-cp", CLASSES.toString(), "TailLab"));
        cmd.addAll(List.of(args));
        ProcessBuilder b = new ProcessBuilder(cmd).redirectErrorStream(true);
        b.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = b.start();
        List<String> out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        return new Run(p.waitFor(), out);
    }

    interface Work { int run(); }

    static long best(Work w) { return bestNs(w) / 1_000_000; }

    static long bestNs(Work w) {
        long best = Long.MAX_VALUE;
        int sink = 0;
        for (int i = 0; i < 5; i++) {
            long t = System.nanoTime();
            sink += w.run();
            best = Math.min(best, System.nanoTime() - t);
        }
        if (sink == 42) System.out.print("");
        return best;
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}

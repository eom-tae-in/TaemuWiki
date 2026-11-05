import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * 18-10 트러블슈팅 플레이북 — 병든 서버(SickApp) 네 가지를 띄우고, 같은 순서의 진찰(Doctor)을 해요.
 *   증상 보기(지연·처리량·큐, 프로세스 CPU, GC) → 스레드별 CPU → 스레드 상태 → 갈래별 증거.
 *   javac -d out PlaybookLab.java && java -Dstdout.encoding=UTF-8 -cp out PlaybookLab
 */
public class PlaybookLab {
    // =============== 병든 서버 ===============
    static volatile Object sink;
    record Session(String id, byte[] data) {}
    static final Map<String, Session> SESSIONS = new ConcurrentHashMap<>();        // leak: 지우지 않는 세션 저장소
    static final Object TOKEN_LOCK = new Object();
    static volatile long tokenExpires = 0;
    static final ExecutorService DOWNSTREAM = Executors.newFixedThreadPool(2, Thread.ofPlatform().name("downstream-", 0).daemon(true).factory());

    static int countItems(String csv) {                                          // cpu: 빈 항목을 만나면 끝나지 않는 반복문(버그)
        String[] items = csv.split(",", -1);
        int i = 0, n = 0;
        while (i < items.length) {
            if (items[i].isEmpty()) continue;                                       // ← i++를 빼먹음
            n += items[i].length();
            i++;
        }
        return n;
    }

    static void handle(String scenario, int n) throws Exception {
        long x = 0;
        for (int i = 0; i < 20_000; i++) x += i * 31L ^ n;                          // 평소 일: 약간의 계산
        sink = x;
        switch (scenario) {
            case "cpu" -> sink = countItems((n % 100 == 7) ? "apple,,banana" : "apple,banana,cherry");   // 100건 중 1건은 빈 항목
            case "leak" -> SESSIONS.put("s-" + n, new Session("s-" + n, new byte[20 * 1024]));
            case "lock" -> {
                synchronized (TOKEN_LOCK) {                                         // 토큰이 만료되면 락을 쥔 채 외부 호출(느림)
                    if (System.currentTimeMillis() > tokenExpires) { Thread.sleep(700); tokenExpires = System.currentTimeMillis() + 1500; }
                }
            }
            case "pool" -> DOWNSTREAM.submit(() -> { Thread.sleep(150); return 1; }).get();   // 느린 하위 서비스, 타임아웃 없음
            default -> { }
        }
    }
    static void sickApp(String scenario) throws Exception {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(8, 8, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>(),
                Thread.ofPlatform().name("http-exec-", 1).factory());
        List<Long> lat = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger seq = new AtomicInteger();
        ScheduledExecutorService gen = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("load-gen").daemon(true).factory());
        gen.scheduleAtFixedRate(() -> {                                              // 초당 200건
            for (int k = 0; k < 2; k++) {
                long t = System.nanoTime(); int n = seq.incrementAndGet();
                pool.execute(() -> { try { handle(scenario, n); } catch (Exception e) { } lat.add(System.nanoTime() - t); });
            }
        }, 0, 10, TimeUnit.MILLISECONDS);
        System.out.println("READY " + ProcessHandle.current().pid());
        while (true) {
            Thread.sleep(1000);
            List<Long> l;
            synchronized (lat) { l = new ArrayList<>(lat); lat.clear(); }
            Collections.sort(l);
            System.out.printf("STAT done=%d p50=%.1f p99=%.1f max=%.1f queue=%d active=%d%n", l.size(), pct(l, 50), pct(l, 99), l.isEmpty() ? 0 : l.get(l.size() - 1) / 1e6, pool.getQueue().size(), pool.getActiveCount());
        }
    }
    static double pct(List<Long> l, int p) { return l.isEmpty() ? 0 : l.get(Math.min(l.size() - 1, l.size() * p / 100)) / 1e6; }

    // =============== 진찰 ===============
    static final Path BIN = Path.of(System.getProperty("java.home"), "bin");
    static List<String> tool(String t, String... a) throws Exception {
        List<String> c = new ArrayList<>(List.of(BIN.resolve(t).toString())); c.addAll(List.of(a));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static long ticks(Path stat) { try { String[] f = Files.readString(stat).replaceAll(".*\\) ", "").split(" "); return Long.parseLong(f[11]) + Long.parseLong(f[12]); } catch (IOException e) { return 0; } }
    static Map<String, Long> threadTicks(String pid) throws IOException {
        Map<String, Long> m = new HashMap<>();
        try (Stream<Path> s = Files.list(Path.of("/proc", pid, "task"))) { s.forEach(t -> m.put(t.getFileName().toString(), ticks(t.resolve("stat")))); }
        return m;
    }
    static String comm(String pid, String tid) { try { return Files.readString(Path.of("/proc", pid, "task", tid, "comm")).trim(); } catch (IOException e) { return "?"; } }
    static Map<String, List<String>> dump(String pid) throws Exception {
        Map<String, List<String>> m = new LinkedHashMap<>(); List<String> cur = null;
        for (String l : tool("jcmd", pid, "Thread.print")) {
            if (l.startsWith("JNI global") || l.startsWith("Found")) break;
            if (l.startsWith("\"")) { cur = new ArrayList<>(); m.put(l.substring(1, l.indexOf('"', 1)), cur); }
            if (cur != null) cur.add(l);
        }
        return m;
    }
    static String state(List<String> b) { return b.stream().filter(l -> l.contains("java.lang.Thread.State:")).findFirst().map(l -> l.trim().substring(24)).orElse("-"); }
    static List<String> frames(List<String> b, int n) { return b.stream().map(String::trim).filter(l -> l.startsWith("at ") || l.startsWith("- ")).limit(n).map(l -> l.replaceAll("\\(java\\.base@[^/]+/", "(").replaceAll("\\s+", " ")).toList(); }

    record App(Process p, String pid, BlockingQueue<String> stats) {}
    static App start(String scenario, String... jvm) throws Exception {
        List<String> c = new ArrayList<>(List.of(BIN.resolve("java").toString())); c.addAll(List.of(jvm));
        c.addAll(List.of("-cp", System.getProperty("java.class.path"), "PlaybookLab", "sick", scenario));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
        String l, pid = null;
        while ((l = r.readLine()) != null) if (l.startsWith("READY")) { pid = l.split(" ")[1]; break; }
        BlockingQueue<String> q = new LinkedBlockingQueue<>();
        Thread.ofPlatform().daemon().start(() -> { try { String x; while ((x = r.readLine()) != null) if (x.startsWith("STAT")) q.add(x); } catch (IOException e) { } });
        return new App(p, pid, q);
    }

    static void examine(String title, String scenario, int warmSec, String... jvm) throws Exception {
        System.out.println("\n━━ " + title + " ━━");
        App a = start(scenario, jvm);
        Thread.sleep(warmSec * 1000L);
        String pid = a.pid();
        // 1) 증상
        List<String> st = new ArrayList<>(); a.stats().drainTo(st);
        st.stream().skip(Math.max(0, st.size() - 3)).forEach(s -> System.out.println("   ① 앱 지표  " + s.substring(5)));
        long p0 = ticks(Path.of("/proc", pid, "stat")); Map<String, Long> t0 = threadTicks(pid);
        Thread.sleep(1000);
        long p1 = ticks(Path.of("/proc", pid, "stat")); Map<String, Long> t1 = threadTicks(pid);
        System.out.printf("   ① 프로세스 CPU %.0f%% (CPU 2개 = 200%%)%n", (p1 - p0) * 100.0 / 100);   // 리눅스 틱 = 1/100초
        List<String> gc = tool("jstat", "-gcutil", pid, "1000", "3");
        System.out.println("   ① jstat -gcutil   " + gc.get(0).trim().replaceAll("\\s+", " "));
        gc.stream().skip(1).forEach(g -> System.out.println("                     " + g.trim().replaceAll("\\s+", " ")));
        // 2) 스레드별 CPU (top -H 대신 /proc/<pid>/task)
        List<Map.Entry<String, Long>> hot = t1.entrySet().stream().map(e -> Map.entry(e.getKey(), e.getValue() - t0.getOrDefault(e.getKey(), 0L)))
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(4).toList();
        System.out.println("   ② 스레드별 CPU 상위: " + hot.stream().map(e -> comm(pid, e.getKey()) + "(tid " + e.getKey() + ") " + e.getValue() + "%").toList());
        // 3) 스레드 상태
        Map<String, List<String>> d = dump(pid);
        Map<String, Long> census = d.entrySet().stream().filter(e -> e.getKey().startsWith("http-exec-")).collect(Collectors.groupingBy(e -> state(e.getValue()), TreeMap::new, Collectors.counting()));
        System.out.println("   ③ 일꾼 http-exec-* 상태: " + census);
        Map<String, Long> tops = d.entrySet().stream().filter(e -> e.getKey().startsWith("http-exec-")).collect(Collectors.groupingBy(e -> frames(e.getValue(), 1).stream().findFirst().orElse("-"), Collectors.counting()));
        System.out.println("   ③ 일꾼의 맨 위 프레임: " + tops.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(3).map(e -> e.getValue() + "× " + e.getKey()).toList());
        // 4) 갈래별 증거
        switch (scenario) {
            case "cpu" -> {
                String tid = hot.get(0).getKey();
                d.values().stream().filter(b -> b.get(0).contains("nid=" + tid + " ")).findFirst().ifPresent(b -> {
                    System.out.println("   ④ 가장 뜨거운 tid " + tid + " = 덤프의 nid=" + tid + " → " + b.get(0).substring(1, b.get(0).indexOf('"', 1)));
                    System.out.println("        " + state(b));
                    frames(b, 4).forEach(f -> System.out.println("        " + f));
                });
            }
            case "leak" -> {
                List<String> h1 = tool("jcmd", pid, "GC.class_histogram");
                Thread.sleep(5000);
                List<String> h2 = tool("jcmd", pid, "GC.class_histogram");
                Map<String, long[]> m1 = histo(h1), m2 = histo(h2);
                System.out.println("   ④ GC.class_histogram 5초 간격 두 번 — 살아 있는 바이트가 가장 많이 는 클래스:");
                m2.entrySet().stream().map(e -> Map.entry(e.getKey(), new long[] { e.getValue()[0] - m1.getOrDefault(e.getKey(), new long[2])[0], e.getValue()[1] - m1.getOrDefault(e.getKey(), new long[2])[1] }))
                        .sorted((x, y) -> Long.compare(y.getValue()[1], x.getValue()[1])).limit(6)
                        .forEach(e -> System.out.printf("        %-46s +%,8d개  +%,12d B%n", e.getKey(), e.getValue()[0], e.getValue()[1]));
                List<String> after = tool("jstat", "-gcutil", pid);
                System.out.println("   ④ 그 뒤 jstat: " + after.get(1).trim().replaceAll("\\s+", " "));
            }
            case "lock" -> {
                Map<String, Integer> waits = new TreeMap<>();
                String owner = null; List<String> ownerFrames = List.of();
                for (int k = 0; k < 3; k++) {
                    Map<String, List<String>> dk = dump(pid);
                    for (var e : dk.entrySet()) for (String f : frames(e.getValue(), 6)) if (f.startsWith("- waiting to lock")) waits.merge(f.replaceAll("<0x[0-9a-f]+>", "<주소>"), 1, Integer::sum);
                    for (var e : dk.entrySet()) {
                        List<String> fr = frames(e.getValue(), 8);
                        if (fr.stream().anyMatch(f -> f.startsWith("- locked") && f.contains("java.lang.Object")) && e.getKey().startsWith("http-exec-")) { owner = e.getKey() + " (" + state(e.getValue()) + ")"; ownerFrames = fr; }
                    }
                    Thread.sleep(400);
                }
                System.out.println("   ④ 덤프 세 장에서 기다리는 락: " + waits);
                System.out.println("   ④ 그 락의 주인: " + owner);
                ownerFrames.stream().limit(6).forEach(f -> System.out.println("        " + f));
            }
            case "pool" -> {
                d.entrySet().stream().filter(e -> e.getKey().startsWith("http-exec-1")).findFirst().ifPresent(e -> {
                    System.out.println("   ④ 일꾼 하나의 스택: " + e.getKey() + " (" + state(e.getValue()) + ")");
                    frames(e.getValue(), 8).forEach(f -> System.out.println("        " + f));
                });
                System.out.println("   ④ 하위 서비스 스레드: " + d.entrySet().stream().filter(e -> e.getKey().startsWith("downstream-")).map(e -> e.getKey() + " " + state(e.getValue()) + " @ " + frames(e.getValue(), 1)).toList());
            }
            default -> { }
        }
        a.p().destroy(); a.p().waitFor();
    }
    static Map<String, long[]> histo(List<String> h) {
        Map<String, long[]> m = new HashMap<>();
        for (String l : h) { String[] f = l.trim().split("\\s+"); if (f.length >= 4 && f[0].endsWith(":")) m.put(f[3], new long[] { Long.parseLong(f[1]), Long.parseLong(f[2]) }); }
        return m;
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("sick")) { sickApp(a[1]); return; }
        System.out.println("병든 서버: 일꾼 8명(http-exec-1..8), 초당 200건 요청. 같은 순서로 진찰 — ① 증상 ② 스레드별 CPU ③ 스레드 상태 ④ 갈래별 증거");
        examine("건강한 서버 (비교 기준)", "ok", 4);
        examine("증상 A: CPU가 치솟고 응답이 밀림", "cpu", 6);
        examine("증상 B: 메모리가 계속 늚", "leak", 6, "-Xmx384m");
        examine("증상 C: CPU는 한가한데 응답이 가끔 느림", "lock", 6);
        examine("증상 D: CPU도 한가, 응답이 계속 느려지고 큐가 쌓임", "pool", 6);
    }
}

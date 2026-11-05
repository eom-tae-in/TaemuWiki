import java.io.FileInputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * 28-02 자바 코드 리뷰 체크리스트 실습.
 * 실행: java -Dstdout.encoding=UTF-8 ReviewLab.java   (약 10초, work/는 끝나면 지워요)
 * 리뷰에서 자주 지적하는 코드를 "고치기 전 / 고친 뒤"로 나란히 돌려 결과를 비교해요.
 */
public class ReviewLab {
    static final Path WORK = Path.of("work");

    public static void main(String[] args) throws Exception {
        deleteWork();
        Files.createDirectories(WORK);
        try {
            lint();
            correctness();
            resources();
            concurrency();
            performance();
            api();
        } finally {
            deleteWork();
        }
    }

    // ───────────── ① 기계에게 맡길 것: javac -Xlint ─────────────
    static final String BAD = """
            package p;
            import java.io.*;
            import java.util.*;
            public class Bad implements Serializable {
                protected String name;
                public Bad() { init(); }
                protected void init() { name = "x"; }
                static int count;
                @Override public boolean equals(Object o) { return o instanceof Bad b && Objects.equals(name, b.name); }
                int grade(int n) {
                    switch (n) {
                        case 1: count++;
                        case 2: return 2;
                        default: return 0;
                    }
                }
                int bad() { try { throw new RuntimeException(); } finally { return 1; } }
                void misc() throws Exception {
                    List list = new ArrayList();
                    list.add("x");
                    String s = (String) "y";
                    int z = 1 / 0;
                    if (z > 0);
                    Integer boxed = new Integer(5);
                    try (var r = new StringReader("r")) { }
                    Bad b = new Bad();
                    b.count = 2;
                    synchronized (Integer.valueOf(1)) { }
                }
            }
            """;

    static void lint() throws Exception {
        System.out.println("① 리뷰 전에 컴파일러가 먼저 잡게 하기 — 실수 14가지를 넣은 Bad.java");
        Path src = WORK.resolve("p/Bad.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, BAD);
        for (List<String> opts : List.of(List.<String>of(), List.of("-Xlint:all"), List.of("-Xlint:all", "-Werror"))) {
            StringWriter sw = new StringWriter();
            List<String> a = new ArrayList<>(opts);
            a.addAll(List.of("-d", WORK.resolve("out").toString(), src.toString()));
            int rc = java.util.spi.ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(sw), new PrintWriter(sw), a.toArray(String[]::new));
            Map<String, Integer> cats = new TreeMap<>();
            Matcher m = Pattern.compile("warning: \\[([a-z-]+)\\]").matcher(sw.toString());
            while (m.find()) cats.merge(m.group(1), 1, Integer::sum);
            long notes = sw.toString().lines().filter(l -> l.startsWith("Note:")).count();
            System.out.printf("  javac %-18s 종료 코드 %d · 경고 %2d개 · Note 줄 %d · 분류 %s%n",
                    opts.isEmpty() ? "(옵션 없음)" : String.join(" ", opts), rc, cats.values().stream().mapToInt(i -> i).sum(), notes, cats.keySet());
        }
    }

    // ───────────── ② 정확성 ─────────────
    static final class PointNoHash {
        final int x, y;
        PointNoHash(int x, int y) { this.x = x; this.y = y; }
        @Override public boolean equals(Object o) { return o instanceof PointNoHash p && p.x == x && p.y == y; }
    }

    record Point(int x, int y) {}

    static void correctness() throws Exception {
        System.out.println("② 정확성 — 컴파일은 되지만 틀리는 코드");
        Set<PointNoHash> s1 = new HashSet<>();
        s1.add(new PointNoHash(1, 2)); s1.add(new PointNoHash(1, 2));
        Set<Point> s2 = new HashSet<>();
        s2.add(new Point(1, 2)); s2.add(new Point(1, 2));
        row("equals만 재정의(hashCode 없음)", "HashSet 크기 " + s1.size() + ", contains=" + s1.contains(new PointNoHash(1, 2)),
                "record: 크기 " + s2.size() + ", contains=" + s2.contains(new Point(1, 2)));

        List<Integer> key = new ArrayList<>(List.of(1));
        Map<List<Integer>, String> m = new HashMap<>();
        m.put(key, "v");
        key.add(2);
        Map<List<Integer>, String> m2 = new HashMap<>();
        m2.put(List.copyOf(List.of(1)), "v");
        row("가변 객체를 맵 키로 쓰고 나서 바꿈", "get=" + m.get(key) + ", size=" + m.size() + " (항목은 있는데 못 찾음)",
                "불변 키(List.copyOf): get=" + m2.get(List.of(1)));

        row("new BigDecimal(0.1)", new BigDecimal(0.1).toString().substring(0, 24) + "…",
                "BigDecimal.valueOf(0.1) → " + BigDecimal.valueOf(0.1));
        BigDecimal a = new BigDecimal("2.0"), b = new BigDecimal("2.00");
        row("금액 비교에 equals", "2.0 equals 2.00 → " + a.equals(b) + ", HashSet 크기 " + new HashSet<>(List.of(a, b)).size(),
                "compareTo → " + a.compareTo(b) + ", stripTrailingZeros 후 equals → " + a.stripTrailingZeros().equals(b.stripTrailingZeros()));
        Integer i1 = 127, i2 = 127, i3 = 128, i4 = 128;
        row("박싱 값을 ==로 비교", "127==127 " + (i1 == i2) + ", 128==128 " + (i3 == i4), "equals: " + i3.equals(i4));

        int[] bad = sharedFormatter(new SimpleDateFormat("yyyy-MM-dd"));
        int[] good = sharedFormatter(null);
        row("SimpleDateFormat을 스레드끼리 공유", "2스레드 × 20,000번 중 틀린 결과 " + bad[0] + " · 예외 " + bad[1],
                "DateTimeFormatter: 틀림 " + good[0] + " · 예외 " + good[1]);
    }

    /** fmt가 null이면 DateTimeFormatter(불변·스레드 안전) */
    static int[] sharedFormatter(SimpleDateFormat fmt) throws Exception {
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        AtomicInteger wrong = new AtomicInteger(), ex = new AtomicInteger();
        String[] days = {"2026-01-15", "1999-12-31"};
        List<Thread> ts = new ArrayList<>();
        for (int t = 0; t < 2; t++) {
            String day = days[t];
            ts.add(Thread.ofPlatform().start(() -> {
                for (int i = 0; i < 20_000; i++) {
                    try {
                        String back;
                        if (fmt != null) {
                            Date d = fmt.parse(day);
                            back = fmt.format(d);
                        } else {
                            back = LocalDate.parse(day, dtf).format(dtf);
                        }
                        if (!back.equals(day)) wrong.incrementAndGet();
                    } catch (Exception e) {
                        ex.incrementAndGet();
                    }
                }
            }));
        }
        for (Thread t : ts) t.join();
        return new int[]{wrong.get(), ex.get()};
    }

    // ───────────── ③ 자원과 실패 ─────────────
    static void resources() throws Exception {
        System.out.println("③ 자원과 실패 — 조용히 새는 것들");
        Path f = WORK.resolve("data.txt");
        Files.writeString(f, "hello");
        long fd0 = fds();
        List<FileInputStream> leaked = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            FileInputStream in = new FileInputStream(f.toFile());
            in.read();
            if (i < 0) leaked.add(in);        // 참조를 남기지 않음: close도 안 함
        }
        long fd1 = fds();
        System.gc();
        Thread.sleep(300);
        long fd2 = fds();
        for (int i = 0; i < 500; i++) {
            try (FileInputStream in = new FileInputStream(f.toFile())) { in.read(); }
        }
        long fd3 = fds();
        row("스트림을 닫지 않음(500번 열기)", "열린 파일 +" + (fd1 - fd0) + "개 → System.gc() 뒤 +" + (fd2 - fd0) + "개(Cleaner가 언젠가 닫음)",
                "try-with-resources: +" + (fd3 - fd2) + "개");

        AtomicInteger uncaught = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(1, r -> {
            Thread t = new Thread(r);
            t.setUncaughtExceptionHandler((th, e) -> uncaught.incrementAndGet());
            return t;
        });
        Future<?> fut = pool.submit(() -> { throw new IllegalStateException("boom"); });
        Thread.sleep(100);
        int afterSubmit = uncaught.get();
        String got;
        try { fut.get(); got = "값"; } catch (ExecutionException e) { got = "ExecutionException(" + e.getCause().getMessage() + ")"; }
        pool.execute(() -> { throw new IllegalStateException("boom"); });
        Thread.sleep(100);
        int afterExecute = uncaught.get() - afterSubmit;
        pool.shutdown();
        pool.awaitTermination(1, TimeUnit.SECONDS);
        row("submit한 작업의 예외", "예외 처리기 호출 " + afterSubmit + "번(로그 0줄, 조용히 사라짐)",
                "Future.get() → " + got + " · execute는 처리기 " + afterExecute + "번");

        for (boolean restore : new boolean[]{false, true}) {
            ExecutorService p = Executors.newSingleThreadExecutor();
            AtomicInteger loops = new AtomicInteger();
            p.submit(() -> {
                while (loops.incrementAndGet() < 200) {        // 안전장치: 최대 200번(약 2초)
                    try {
                        Thread.sleep(10);
                    } catch (InterruptedException e) {
                        if (restore) { Thread.currentThread().interrupt(); return; }
                        // ❌ 삼켜 버림: 인터럽트 상태가 지워져서 아무도 멈추라는 걸 모름
                    }
                }
            });
            Thread.sleep(50);
            p.shutdownNow();
            long t = System.nanoTime();
            boolean done = p.awaitTermination(500, TimeUnit.MILLISECONDS);
            String r = "shutdownNow 뒤 0.5초 안에 끝남=" + done + " (" + (System.nanoTime() - t) / 1_000_000 + " ms)";
            if (!restore) { p.awaitTermination(5, TimeUnit.SECONDS); System.out.printf("  %-34s %s%n", "InterruptedException을 삼킴", r); }
            else System.out.printf("  %-34s %s%n", "  → 인터럽트 복원 후 return", r);
        }

        ThreadLocal<String> user = new ThreadLocal<>();
        ExecutorService one = Executors.newSingleThreadExecutor();
        one.submit(() -> user.set("kim")).get();                         // 요청 1: 지우지 않음
        String leak = one.submit(user::get).get();                       // 요청 2: 다른 사용자인데…
        one.submit(() -> { user.set("lee"); try { /* 일 */ } finally { user.remove(); } }).get();
        String clean = one.submit(user::get).get();
        one.shutdown();
        row("스레드 풀에서 ThreadLocal을 안 지움", "다음 요청이 본 사용자 = " + leak, "finally에서 remove(): " + clean);
    }

    static long fds() throws IOException {
        try (Stream<Path> s = Files.list(Path.of("/proc/self/fd"))) { return s.count(); }
    }

    // ───────────── ④ 동시성 ─────────────
    static void concurrency() throws Exception {
        System.out.println("④ 동시성 — 스레드 안전한 자료구조를 써도 생기는 경쟁");
        for (boolean atomic : new boolean[]{false, true}) {
            List<Integer> res = new ArrayList<>();
            for (int run = 0; run < 3; run++) {
                ConcurrentHashMap<String, Integer> counts = new ConcurrentHashMap<>();
                Runnable inc = () -> {
                    for (int i = 0; i < 100_000; i++) {
                        if (atomic) counts.merge("k", 1, Integer::sum);
                        else {
                            Integer v = counts.get("k");                  // ❌ 읽고
                            counts.put("k", v == null ? 1 : v + 1);       //    쓰기: 사이에 끼어들 수 있음
                        }
                    }
                };
                Thread a = Thread.ofPlatform().start(inc), b = Thread.ofPlatform().start(inc);
                a.join(); b.join();
                res.add(counts.get("k"));
            }
            System.out.printf("  %-34s 2스레드 × 100,000번 → %s (기대 200000)%n", atomic ? "  → merge(\"k\", 1, Integer::sum)" : "ConcurrentHashMap에 get 후 put", res);
        }
        List<String> sizes = new ArrayList<>();
        for (int run = 0; run < 3; run++) {
            List<Integer> out = new ArrayList<>();
            try {
                IntStream.range(0, 100_000).parallel().forEach(out::add);
                sizes.add("size " + out.size());
            } catch (RuntimeException e) {
                sizes.add(e.getClass().getSimpleName());
            }
        }
        int ok = IntStream.range(0, 100_000).parallel().boxed().toList().size();
        row("병렬 스트림에서 ArrayList에 add", "100,000개 → " + sizes, "boxed().toList(): size " + ok);
    }

    // ───────────── ⑤ 성능 ─────────────
    static int expensiveCalls;

    static String expensive() { expensiveCalls++; return "x".repeat(100); }

    static void performance() {
        System.out.println("⑤ 성능 — 리뷰에서 바로 보이는 비용 (각 3번 중 최소 ms)");
        long concat = best(() -> { String s = ""; for (int i = 0; i < 30_000; i++) s += "x"; return s.length(); });
        long sb = best(() -> { StringBuilder b = new StringBuilder(); for (int i = 0; i < 30_000; i++) b.append("x"); return b.length(); });
        row("반복문 안에서 String +=", "30,000번 " + concat + " ms", "StringBuilder " + sb + " ms");

        String[] in = {"abc123", "hello", "zz9", "Q1"};
        long matches = best(() -> { int c = 0; for (int i = 0; i < 200_000; i++) if (in[i & 3].matches("[a-z]+\\d+")) c++; return c; });
        Pattern p = Pattern.compile("[a-z]+\\d+");
        long compiled = best(() -> { int c = 0; for (int i = 0; i < 200_000; i++) if (p.matcher(in[i & 3]).matches()) c++; return c; });
        row("반복문 안에서 String.matches", "200,000번 " + matches + " ms(매번 정규식 컴파일)", "미리 compile한 Pattern " + compiled + " ms");

        System.Logger log = System.getLogger("review");   // 기본(JUL) 수준 INFO → DEBUG는 꺼져 있음
        expensiveCalls = 0;
        for (int i = 0; i < 10_000; i++) log.log(System.Logger.Level.DEBUG, "state=" + expensive());
        int eager = expensiveCalls;
        expensiveCalls = 0;
        for (int i = 0; i < 10_000; i++) log.log(System.Logger.Level.DEBUG, () -> "state=" + expensive());
        row("꺼진 DEBUG 로그에 문자열 연결", "10,000번 → expensive() " + eager + "번 호출", "Supplier 람다: " + expensiveCalls + "번");
    }

    interface Work { int run(); }

    static long best(Work w) {
        long best = Long.MAX_VALUE;
        int sink = 0;
        for (int i = 0; i < 3; i++) {
            long t = System.nanoTime();
            sink += w.run();
            best = Math.min(best, (System.nanoTime() - t) / 1_000_000);
        }
        if (sink == 42) System.out.print("");
        return best;
    }

    // ───────────── ⑥ API 경계 ─────────────
    static final class Team {
        private final List<String> members = new ArrayList<>(List.of("kim"));
        private final String[] roles = {"lead"};
        List<String> leakyMembers() { return members; }                         // ❌ 내부 리스트 그대로
        List<String> viewMembers() { return Collections.unmodifiableList(members); }
        List<String> copyMembers() { return List.copyOf(members); }
        String[] leakyRoles() { return roles; }                                 // ❌ 내부 배열 그대로
        String[] copyRoles() { return roles.clone(); }
        void join(String name) { members.add(name); }
    }

    static void api() {
        System.out.println("⑥ API 경계 — 내부 상태를 밖으로 흘리기");
        Team t = new Team();
        t.leakyMembers().add("intruder");
        t.leakyRoles()[0] = "hacked";
        String afterLeak = t.members + " " + t.roles[0];
        Team u = new Team();
        List<String> view = u.viewMembers();
        List<String> copy = u.copyMembers();
        String viewAdd;
        try { view.add("x"); viewAdd = "추가됨"; } catch (UnsupportedOperationException e) { viewAdd = "UOE"; }
        u.join("lee");
        u.copyRoles()[0] = "hacked";
        row("내부 리스트·배열을 그대로 반환", "밖에서 바꾼 뒤 내부 상태 " + afterLeak, "복사본 반환: 역할 " + u.roles[0]);
        row("unmodifiableList(뷰) vs List.copyOf(복사)", "뷰에 add → " + viewAdd + ", 원본이 바뀐 뒤 뷰 " + view,
                "복사본 " + copy);
    }

    static void row(String what, String bad, String good) {
        System.out.printf("  %-34s ❌ %s%n  %-34s ✅ %s%n", what, bad, "", good);
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}

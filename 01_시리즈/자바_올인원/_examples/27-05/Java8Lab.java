import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Calendar;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;
import java.util.spi.ToolProvider;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 27-05 Java 8 — ① 람다 vs 익명 클래스(클래스 파일 수·객체 재사용), ② 스트림의 지연 평가, ③ Optional의 orElse 함정,
 * ④ java.time vs Calendar, ⑤ default 메서드, ⑥ PermGen → Metaspace, ⑦ LongAdder·CompletableFuture. 파일은 work/에만 두고 지워요.
 */
public class Java8Lab {
    static final Path W = Path.of("work");

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            lambdas();
            streams();
            optional();
            time();
            defaults();
            metaspace();
            concurrency();
        } finally {
            clean();
        }
    }

    // ---------- ① 람다 ----------

    static Supplier<String> lambda() { return () -> "hi"; }
    static Supplier<String> anonymous() { return new Supplier<String>() { public String get() { return "hi"; } }; }
    static Supplier<String> capturing(String s) { return () -> s; }

    static void lambdas() throws IOException {
        System.out.println("① 람다(JSR 335) vs 익명 클래스");
        String src = """
                import java.util.function.*;
                public class L {
                    Runnable a = new Runnable() { public void run() { } };
                    Runnable b = new Runnable() { public void run() { } };
                    Supplier<String> c = new Supplier<String>() { public String get() { return "x"; } };
                    Runnable d = () -> { };
                    Runnable e = () -> { };
                    Supplier<String> f = () -> "x";
                }
                """;
        Path dir = W.resolve("lam");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("L.java"), src);
        ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(new StringWriter()),
                "--release", "8", "-d", dir.toString(), dir.resolve("L.java").toString());
        try (Stream<Path> s = Files.list(dir)) {
            System.out.println("  익명 클래스 3개 + 람다 3개를 컴파일 → 클래스 파일 " + s.filter(p -> p.toString().endsWith(".class")).map(p -> p.getFileName().toString()).sorted().toList()
                    + " (람다는 파일이 안 생기고 실행 중에 만들어져요)");
        }
        System.out.println("  같은 식을 두 번 평가: 캡처 없는 람다 같은 객체? " + (lambda() == lambda()) + " | 익명 클래스 같은 객체? " + (anonymous() == anonymous())
                + " | 값을 캡처한 람다 같은 객체? " + (capturing("a") == capturing("a")));
        System.out.println("  람다 객체의 클래스: 숨은 클래스? " + lambda().getClass().isHidden() + " | 익명 클래스 이름 " + anonymous().getClass().getName());
        System.out.println();
    }

    // ---------- ② 스트림 ----------

    static void streams() {
        System.out.println("② 스트림 — 원소마다 파이프라인을 끝까지 흘리고, 필요한 만큼만 계산해요");
        List<String> log = new ArrayList<>();
        Optional<Integer> first = Stream.of(1, 2, 3, 4, 5)
                .map(x -> { log.add("map" + x); return x * 2; })
                .filter(x -> { log.add("filter" + x); return x > 4; })
                .findFirst();
        System.out.println("  map → filter → findFirst: 결과 " + first.orElseThrow() + ", 실행 순서 " + log + " (4·5는 아예 안 봄)");
        Stream<Integer> notRun = Stream.of(1, 2, 3).peek(x -> log.add("peek" + x));
        System.out.println("  최종 연산 없는 스트림의 peek 실행 횟수 → " + log.stream().filter(s -> s.startsWith("peek")).count() + "(최종 연산이 있어야 시작)");
        notRun.close();
        System.out.println("  Collectors.groupingBy: " + Stream.of("kim", "lee", "park", "choi", "ahn").collect(Collectors.groupingBy(String::length, Collectors.toList())));
        System.out.println();
    }

    // ---------- ③ Optional ----------

    static int made;
    static String make(String s) { made++; return s; }

    static void optional() {
        System.out.println("③ Optional — orElse의 인자는 값이 있어도 먼저 계산돼요");
        made = 0;
        String a = Optional.of("있음").orElse(make("기본값"));
        int afterOrElse = made;
        String b = Optional.of("있음").orElseGet(() -> make("기본값"));
        System.out.println("  orElse → " + a + ", make 호출 " + afterOrElse + "번 | orElseGet → " + b + ", 추가 호출 " + (made - afterOrElse) + "번");
        System.out.println("  Optional.ofNullable(null).map(String::length).orElse(-1) → " + Optional.ofNullable((String) null).map(String::length).orElse(-1));
        System.out.println();
    }

    // ---------- ④ java.time ----------

    static void time() {
        System.out.println("④ java.time(JSR 310) vs Calendar");
        String bad;
        try {
            bad = LocalDate.of(2026, 2, 30).toString();
        } catch (DateTimeException e) {
            bad = "DateTimeException: " + e.getMessage();
        }
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2026, Calendar.FEBRUARY, 30);
        System.out.println("  2026-02-30 → java.time: " + bad + " | Calendar: " + String.format("%tF", c) + "(조용히 넘김)");
        LocalDate d = LocalDate.of(2024, 2, 29);
        LocalDate next = d.plusYears(1);
        System.out.println("  불변: d.plusYears(1) → " + next + ", d는 그대로 " + d + " | 월은 1부터: " + LocalDate.of(2026, 10, 30).getMonth());
        System.out.println();
    }

    // ---------- ⑤ default 메서드 ----------

    interface Greeter { default String hello() { return "기본 인사"; } String name(); }

    static void defaults() {
        System.out.println("⑤ default 메서드 — 인터페이스에 메서드를 추가해도 구현 클래스가 깨지지 않게");
        Greeter g = () -> "kim";
        List<String> names = new ArrayList<>(List.of("park", "kim", "lee"));
        names.sort(Comparator.naturalOrder());                    // List.sort도 8에 추가된 default 메서드
        names.removeIf(n -> n.startsWith("l"));
        System.out.println("  " + g.hello() + " " + g.name() + " | List.sort·removeIf(default 메서드) → " + names
                + " | Base64(8) " + Base64.getEncoder().encodeToString("자바8".getBytes(StandardCharsets.UTF_8)) + " | String.join " + String.join("-", "a", "b"));
        System.out.println();
    }

    // ---------- ⑥ Metaspace ----------

    static void metaspace() throws Exception {
        System.out.println("⑥ PermGen 제거(JEP 122) → Metaspace");
        List<String> pools = new ArrayList<>();
        for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) {
            if (p.getName().contains("Metaspace") || p.getName().contains("Class") || p.getName().contains("Perm")) {
                pools.add(p.getName() + " " + p.getUsage().getUsed() / (1 << 20) + "MB");
            }
        }
        System.out.println("  메모리 풀: " + pools + " (PermGen 없음)");
        String java = ProcessHandle.current().info().command().orElseThrow();
        ProcessBuilder pb = new ProcessBuilder(java, "-XX:MaxPermSize=256m", "-version").redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int rc = p.waitFor();
        System.out.println("  java -XX:MaxPermSize=256m → " + out.lines().findFirst().orElse("?") + " (종료 코드 " + rc + ", 8에선 경고만 남기고 무시, 지금은 시작 실패)");
        System.out.println();
    }

    // ---------- ⑦ 동시성 ----------

    static void concurrency() throws Exception {
        System.out.println("⑦ LongAdder·CompletableFuture(8) — 스레드 2개가 1000만 번씩 더하기");
        for (String kind : List.of("AtomicLong", "LongAdder")) {
            long best = Long.MAX_VALUE, total = 0;
            for (int r = 0; r < 3; r++) {
                AtomicLong al = new AtomicLong();
                LongAdder la = new LongAdder();
                ExecutorService ex = Executors.newFixedThreadPool(2);
                long t0 = System.nanoTime();
                for (int t = 0; t < 2; t++) ex.submit(() -> { for (int i = 0; i < 10_000_000; i++) { if (kind.equals("AtomicLong")) al.incrementAndGet(); else la.increment(); } });
                ex.shutdown();
                ex.awaitTermination(1, TimeUnit.MINUTES);
                best = Math.min(best, System.nanoTime() - t0);
                total = kind.equals("AtomicLong") ? al.get() : la.sum();
            }
            System.out.printf("  %-11s %6.1f ms | 합계 %,d%n", kind, best / 1e6, total);
        }
        String combined = java.util.concurrent.CompletableFuture.supplyAsync(() -> "주문")
                .thenCombine(java.util.concurrent.CompletableFuture.supplyAsync(() -> "결제"), (x, y) -> x + "+" + y)
                .thenApply(s -> s + " 완료").get();
        System.out.println("  CompletableFuture 조합 → " + combined);
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

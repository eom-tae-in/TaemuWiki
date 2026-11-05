import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.stream.Stream;

/**
 * 28-03 레거시 코드 다루기 실습.
 * 실행: java -Dstdout.encoding=UTF-8 LegacyLab.java   (약 5초, work/는 끝나면 지워요)
 * 테스트 없는 "레거시" 클래스를 문자열로 들고 있다가 그때그때 컴파일해서,
 * ① 그대로는 테스트 불가 → ② 링크 이음매 → ③ 생성자 이음매 + 특성 테스트 → ④ 리팩터링 검증 → ⑤ 그물의 구멍(돌연변이)
 * 순서로 따라가요.
 */
public class LegacyLab {
    static final Path WORK = Path.of("work");

    // ───────────── 레거시 원본: 테스트도 문서도 없는 청구서 계산 ─────────────
    static final String LEGACY = """
            package legacy;
            import java.math.BigDecimal;
            import java.math.RoundingMode;
            import java.time.DayOfWeek;
            import java.time.LocalDate;
            public class InvoiceService {
                public static String TAX_MODE = "KR";                       // 전역 가변 설정
                public String issue(String type, long amount, boolean coupon) {
                    BigDecimal a = BigDecimal.valueOf(amount);
                    double rate = Db.discountRate(type);                    // 운영 DB를 직접 부름
                    if (type.equals("VIP")) {
                        if (amount >= 100000) a = a.multiply(BigDecimal.valueOf(1 - rate - 0.05));
                        else a = a.multiply(BigDecimal.valueOf(1 - rate));
                    } else if (type.equals("NEW") && coupon) {
                        a = a.subtract(BigDecimal.valueOf(3000));
                        if (a.signum() < 0) a = BigDecimal.ZERO;
                    } else {
                        if (amount > 50000) a = a.multiply(BigDecimal.valueOf(1 - rate));
                    }
                    if (LocalDate.now().getDayOfWeek() == DayOfWeek.FRIDAY && amount > 10000)
                        a = a.subtract(BigDecimal.valueOf(1000));               // 아무도 모르는 금요일 할인
                    if (TAX_MODE.equals("KR")) a = a.multiply(new BigDecimal("1.1"));
                    return "INV-" + System.currentTimeMillis() + " total=" + a.setScale(0, RoundingMode.HALF_UP).toPlainString();
                }
            }
            """;

    static final String REAL_DB = """
            package legacy;
            public class Db {
                public static double discountRate(String type) {
                    throw new IllegalStateException("운영 DB(10.0.0.5:5432)에 연결할 수 없어요");
                }
            }
            """;

    static final String FAKE_DB = """
            package legacy;
            public class Db {   // 테스트용: 클래스 경로 앞에 두면 진짜 Db 대신 로딩돼요
                public static double discountRate(String type) {
                    if ("VIP".equals(type)) return 0.1;
                    if ("REG".equals(type)) return 0.03;
                    return 0.0;
                }
            }
            """;

    // ───────────── ③ 최소 수정: 숨은 의존성 세 가지를 생성자로 빼기(기본 생성자는 예전 동작) ─────────────
    static final String SEAMED = LEGACY
            .replace("import java.time.LocalDate;", "import java.time.LocalDate;\nimport java.time.Clock;\nimport java.util.function.LongSupplier;")
            .replace("    public String issue(", """
                        public interface RateSource { double rate(String type); }
                        private final Clock clock;
                        private final LongSupplier ids;
                        private final RateSource rates;
                        public InvoiceService() { this(Clock.systemDefaultZone(), System::currentTimeMillis, Db::discountRate); }
                        public InvoiceService(Clock clock, LongSupplier ids, RateSource rates) {
                            this.clock = clock; this.ids = ids; this.rates = rates;
                        }
                        public String issue(""")
            .replace("Db.discountRate(type)", "rates.rate(type)")
            .replace("LocalDate.now()", "LocalDate.now(clock)")
            .replace("System.currentTimeMillis()", "ids.getAsLong()");

    // ───────────── ④ 리팩터링: 읽기 쉽게 다시 쓴 버전 ─────────────
    static final String REFACTORED = """
            package legacy;
            import java.math.BigDecimal;
            import java.math.RoundingMode;
            import java.time.Clock;
            import java.time.DayOfWeek;
            import java.time.LocalDate;
            import java.util.function.LongSupplier;
            public class InvoiceService {
                public static String TAX_MODE = "KR";
                public interface RateSource { double rate(String type); }
                private static final BigDecimal VAT = new BigDecimal("1.1");
                private static final BigDecimal VIP_BULK_EXTRA = new BigDecimal("0.05");
                private final Clock clock;
                private final LongSupplier ids;
                private final RateSource rates;
                public InvoiceService() { this(Clock.systemDefaultZone(), System::currentTimeMillis, Db::discountRate); }
                public InvoiceService(Clock clock, LongSupplier ids, RateSource rates) {
                    this.clock = clock; this.ids = ids; this.rates = rates;
                }
                public String issue(String type, long amount, boolean coupon) {
                    BigDecimal rate = BigDecimal.valueOf(rates.rate(type));
                    BigDecimal total = switch (type) {
                        case "VIP" -> scale(amount, amount >= 100_000 ? rate.add(VIP_BULK_EXTRA) : rate);
                        case "NEW" -> coupon ? BigDecimal.valueOf(Math.max(0, amount - 3_000)) : regular(amount, rate);
                        default -> regular(amount, rate);
                    };
                    if (isFriday() && amount > 10_000) total = total.subtract(BigDecimal.valueOf(1_000));
                    if (TAX_MODE.equals("KR")) total = total.multiply(VAT);
                    return "INV-" + ids.getAsLong() + " total=" + total.setScale(0, RoundingMode.HALF_UP).toPlainString();
                }
                private static BigDecimal regular(long amount, BigDecimal rate) {
                    return amount > 50_000 ? scale(amount, rate) : BigDecimal.valueOf(amount);
                }
                private static BigDecimal scale(long amount, BigDecimal discount) {
                    return BigDecimal.valueOf(amount).multiply(BigDecimal.ONE.subtract(discount));
                }
                private boolean isFriday() { return LocalDate.now(clock).getDayOfWeek() == DayOfWeek.FRIDAY; }
            }
            """;

    static final String[] TYPES = {"VIP", "NEW", "REG", "vip", null};
    static final long[] COARSE = {1_000, 8_000, 30_000, 70_000, 150_000};
    static final long[] BOUNDARY = {1_000, 2_999, 3_000, 8_000, 10_000, 10_001, 30_000, 50_000, 50_001, 70_000, 99_999, 100_000, 150_000};
    static final Clock THURSDAY = Clock.fixed(LocalDate.of(2026, 10, 29).atStartOfDay(ZoneId.of("UTC")).toInstant(), ZoneId.of("UTC"));
    static final Clock FRIDAY = Clock.fixed(LocalDate.of(2026, 10, 30).atStartOfDay(ZoneId.of("UTC")).toInstant(), ZoneId.of("UTC"));

    public static void main(String[] args) throws Exception {
        deleteWork();
        try {
            run();
        } finally {
            deleteWork();
        }
    }

    static void run() throws Exception {
        Path real = compile("real", LEGACY, REAL_DB);
        Path fake = compile("fake", FAKE_DB);
        Path seamed = compile("seamed", SEAMED, REAL_DB);
        Path refac = compile("refac", REFACTORED, REAL_DB);

        System.out.println("① 레거시 원본을 그대로 테스트하려 하면");
        try (URLClassLoader cl = loader(real)) {
            System.out.println("  issue(\"VIP\", 70000, false) → " + call(cl, null, "VIP", 70_000, false));
        }

        System.out.println("② 링크 이음매: 코드는 한 글자도 안 바꾸고, 클래스 경로 앞에 가짜 Db를 둬요");
        List<String> g1, g2;
        try (URLClassLoader cl = loader(fake, real)) {
            System.out.println("  issue(\"VIP\", 70000, false) → " + call(cl, null, "VIP", 70_000, false));
            g1 = grid(cl, null, COARSE);
            Thread.sleep(5);
            g2 = grid(cl, null, COARSE);
        }
        System.out.printf("  같은 입력 %d개를 두 번 돌려 비교: 다른 줄 %d개 (예외 줄을 뺀 전부, 청구서 번호에 현재 시각이 들어가서)%n", g1.size(), diff(g1, g2));
        System.out.printf("  번호를 지우고 비교하면 다른 줄 %d개 · 하지만 결과는 오늘이 금요일(%s, 기본 시간대 %s)인지에 따라 바뀌어요%n",
                diff(scrub(g1), scrub(g2)), LocalDate.now().getDayOfWeek(), ZoneId.systemDefault());

        System.out.println("③ 생성자 이음매: 시계·번호·할인율을 생성자로 받게 최소한만 고치기(기본 생성자는 예전 그대로)");
        List<String> origToday, seamDefault;
        try (URLClassLoader a = loader(fake, real); URLClassLoader b = loader(fake, seamed)) {
            origToday = scrub(grid(a, null, BOUNDARY));
            seamDefault = scrub(grid(b, null, BOUNDARY));
        }
        System.out.printf("  원본 vs 이음매 버전(기본 생성자): %d줄 중 다른 줄 %d개 → 고친 것이 동작을 바꾸지 않았어요%n", origToday.size(), diff(origToday, seamDefault));
        List<String> golden, again, friday;
        try (URLClassLoader b = loader(seamed)) {
            golden = grid(b, THURSDAY, BOUNDARY);
            again = grid(b, THURSDAY, BOUNDARY);
            friday = grid(b, FRIDAY, BOUNDARY);
        }
        Path goldenFile = WORK.resolve("golden.txt");
        Files.write(goldenFile, golden);
        System.out.printf("  목요일 고정 시계 + 1부터 세는 번호로 특성 테스트 기록: %d줄(%,d바이트) · 다시 돌리면 다른 줄 %d개%n",
                golden.size(), Files.size(goldenFile), diff(golden, again));
        List<String> fridayDiffs = diffLines(golden, friday);
        System.out.printf("  같은 입력을 금요일 시계로: 다른 줄 %d개 → 숨은 규칙 발견. 예: %s%n", fridayDiffs.size(), fridayDiffs.get(0));
        System.out.println("  기록에 남은 이상한 동작(버그일 수도, 기능일 수도):");
        for (String key : new String[]{"VIP|99999|false", "VIP|100000|false", "NEW|1000|true", "vip|70000|false", "null|1000|false"})
            golden.stream().filter(l -> l.startsWith(key + " ")).forEach(q -> System.out.println("    " + q));
        System.out.printf("    (type이 null인 줄 %d개 모두 NullPointerException)%n", golden.stream().filter(l -> l.startsWith("null|") && l.endsWith("NullPointerException")).count());

        System.out.println("④ 리팩터링한 버전을 특성 테스트로 검증");
        List<String> after;
        try (URLClassLoader c = loader(refac)) {
            after = grid(c, THURSDAY, BOUNDARY);
        }
        List<String> refDiffs = diffLines(golden, after);
        System.out.printf("  golden %d줄 vs 리팩터링: 다른 줄 %d개%n", golden.size(), refDiffs.size());
        refDiffs.forEach(d -> System.out.println("    " + d));

        System.out.println("⑤ 그물에 구멍이 있나 — 이음매 버전에 일부러 작은 결함(돌연변이)을 넣고 특성 테스트가 잡는지");
        String[][] mutants = {
                {"amount >= 100000", "amount > 100000"},
                {"amount > 50000", "amount >= 50000"},
                {"BigDecimal.valueOf(3000)", "BigDecimal.valueOf(2000)"},
                {"a.signum() < 0", "a.signum() <= 0"},
                {"&& amount > 10000", "&& amount >= 10000"},
                {"type.equals(\"NEW\") && coupon", "type.equals(\"NEW\") || coupon"},
                {"RoundingMode.HALF_UP", "RoundingMode.HALF_EVEN"},
                {"1 - rate - 0.05", "1 - rate - 0.04"},
        };
        long[] withHalf = java.util.stream.LongStream.concat(java.util.Arrays.stream(BOUNDARY), java.util.stream.LongStream.of(15)).toArray();
        for (long[] amounts : new long[][]{COARSE, BOUNDARY, withHalf}) {
            List<String> base;
            try (URLClassLoader b = loader(seamed)) { base = grid(b, FRIDAY, amounts); }
            int killed = 0;
            List<String> survivors = new ArrayList<>();
            for (int i = 0; i < mutants.length; i++) {
                String src = SEAMED.replace(mutants[i][0], mutants[i][1]);
                if (src.equals(SEAMED)) throw new IllegalStateException("돌연변이 적용 실패: " + mutants[i][0]);
                Path dir = compile("m" + i + "_" + amounts.length, src, REAL_DB);
                List<String> out;
                try (URLClassLoader m = loader(dir)) { out = grid(m, FRIDAY, amounts); }
                if (diff(base, out) > 0) killed++;
                else survivors.add(mutants[i][1]);
            }
            System.out.printf("  금액 %2d가지(%s) × 고객 5 × 쿠폰 2 = %3d개 입력: 돌연변이 %d개 중 %d개 잡음 · 살아남음 %s%n",
                    amounts.length, amounts == COARSE ? "대충" : amounts == BOUNDARY ? "경계값 포함" : "경계값 + 15원(×1.1 = 16.5)", amounts.length * 10, mutants.length, killed, survivors);
        }
    }

    // ───────────── 도구 ─────────────
    static List<String> grid(URLClassLoader cl, Clock clock, long[] amounts) throws Exception {
        List<String> out = new ArrayList<>();
        long[] seq = {0};
        for (String t : TYPES)
            for (long a : amounts)
                for (boolean c : new boolean[]{false, true})
                    out.add(t + "|" + a + "|" + c + " → " + (clock == null ? call(cl, null, t, a, c) : call(cl, new Object[]{clock, (LongSupplier) () -> ++seq[0]}, t, a, c)));
        return out;
    }

    /** ctor가 null이면 기본 생성자, 아니면 (Clock, LongSupplier, 가짜 할인율) */
    static String call(URLClassLoader cl, Object[] ctor, String type, long amount, boolean coupon) throws Exception {
        Class<?> k = cl.loadClass("legacy.InvoiceService");
        Object svc;
        if (ctor == null) {
            svc = k.getConstructor().newInstance();
        } else {
            Class<?> rs = cl.loadClass("legacy.InvoiceService$RateSource");
            Object rates = java.lang.reflect.Proxy.newProxyInstance(cl, new Class<?>[]{rs}, (p, m, args) -> {
                if (!m.getName().equals("rate")) return m.invoke(p, args);
                String t = (String) args[0];
                return "VIP".equals(t) ? 0.1 : "REG".equals(t) ? 0.03 : 0.0;
            });
            Constructor<?> c = k.getConstructor(Clock.class, LongSupplier.class, rs);
            svc = c.newInstance(ctor[0], ctor[1], rates);
        }
        Method issue = k.getMethod("issue", String.class, long.class, boolean.class);
        try {
            return (String) issue.invoke(svc, type, amount, coupon);
        } catch (InvocationTargetException e) {
            Throwable c = e.getCause();
            return c.getClass().getSimpleName() + (c.getMessage() != null && c.getMessage().contains("DB") ? ": " + c.getMessage() : "");
        }
    }

    static List<String> scrub(List<String> lines) { return lines.stream().map(l -> l.replaceAll("INV-\\d+ ", "INV-# ")).toList(); }

    static int diff(List<String> a, List<String> b) { return diffLines(a, b).size(); }

    static List<String> diffLines(List<String> a, List<String> b) {
        List<String> d = new ArrayList<>();
        for (int i = 0; i < a.size(); i++)
            if (!a.get(i).equals(b.get(i))) d.add(a.get(i) + "  ⇒  " + b.get(i).substring(b.get(i).indexOf("→") + 2));
        return d;
    }

    static Path compile(String name, String... sources) throws IOException {
        Path src = WORK.resolve("src-" + name);
        Path out = WORK.resolve("out-" + name);
        Files.createDirectories(src.resolve("legacy"));
        List<String> args = new ArrayList<>(List.of("-d", out.toString()));
        for (String s : sources) {
            String cls = s.contains("class Db") ? "Db" : "InvoiceService";
            Path f = src.resolve("legacy/" + cls + ".java");
            Files.writeString(f, s);
            args.add(f.toString());
        }
        StringWriter err = new StringWriter();
        int rc = java.util.spi.ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(err), new PrintWriter(err), args.toArray(String[]::new));
        if (rc != 0) throw new IllegalStateException("컴파일 실패 " + name + "\n" + err);
        return out;
    }

    static URLClassLoader loader(Path... dirs) throws IOException {
        URL[] urls = new URL[dirs.length];
        for (int i = 0; i < dirs.length; i++) urls[i] = dirs[i].toUri().toURL();
        return new URLClassLoader(urls, LegacyLab.class.getClassLoader());
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}

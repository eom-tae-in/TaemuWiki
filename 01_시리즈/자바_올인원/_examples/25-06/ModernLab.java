import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** 25-06 모던 자바로 다시 쓰는 패턴 — 같은 패턴을 옛 방식과 새 방식으로 컴파일하고 돌려 봐요. 파일은 work/에만. */
public class ModernLab {
    static final Path W = Path.of("work");
    static final JavaCompiler JAVAC = ToolProvider.getSystemJavaCompiler();

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            strategy();
            stateTypes();
            visitorVsSwitch();
            commandAsData();
            composition();
            values();
        } finally {
            clean();
        }
    }

    // ---------- ① 전략: 클래스 → 익명 클래스 → 람다 ----------

    static void strategy() throws Exception {
        System.out.println("① 전략 — 클래스 셋, 익명 클래스, 람다로 쓴 같은 코드를 컴파일하면");
        String classes = """
                import java.util.*;
                interface Discount { long apply(long won); }
                class None implements Discount { public long apply(long w) { return w; } }
                class Rate implements Discount { public long apply(long w) { return w * 90 / 100; } }
                class Flat implements Discount { public long apply(long w) { return Math.max(0, w - 3000); } }
                public class S1 { public static void main(String[] a) { for (Discount d : List.of(new None(), new Rate(), new Flat())) System.out.print(d.apply(20000) + " "); } }
                """;
        String anonymous = """
                import java.util.*;
                interface Discount { long apply(long won); }
                public class S2 { public static void main(String[] a) {
                    List<Discount> ds = List.of(
                        new Discount() { public long apply(long w) { return w; } },
                        new Discount() { public long apply(long w) { return w * 90 / 100; } },
                        new Discount() { public long apply(long w) { return Math.max(0, w - 3000); } });
                    for (Discount d : ds) System.out.print(d.apply(20000) + " "); } }
                """;
        String lambdas = """
                import java.util.*;
                import java.util.function.LongUnaryOperator;
                public class S3 { public static void main(String[] a) {
                    List<LongUnaryOperator> ds = List.of(w -> w, w -> w * 90 / 100, w -> Math.max(0, w - 3000));
                    for (LongUnaryOperator d : ds) System.out.print(d.applyAsLong(20000) + " "); } }
                """;
        for (String[] v : new String[][] {{"클래스 셋", "s1", "S1", classes}, {"익명 클래스", "s2", "S2", anonymous}, {"람다", "s3", "S3", lambdas}}) {
            Path dir = compile(v[1], v[2], v[3]);
            List<String> files;
            try (Stream<Path> s = Files.list(dir)) { files = s.map(p -> p.getFileName().toString()).sorted().toList(); }
            System.out.printf("  %-8s 소스 %2d줄 → 클래스 파일 %d개 %s → 실행 %s%n", v[0], v[3].strip().lines().count(), files.size(), files, runMain(dir, v[2]));
        }
        Runnable lambda = () -> { };
        Runnable anon = new Runnable() { public void run() { } };
        Supplier<Runnable> nonCapturing = () -> () -> { };
        int[] box = {0};
        Supplier<Runnable> capturing = () -> () -> box[0]++;
        System.out.println("  실행 중: 람다 클래스는 숨은 클래스? " + lambda.getClass().isHidden() + " (이름에 $$Lambda? "
                + lambda.getClass().getName().contains("$$Lambda") + ") | 익명 클래스는? " + anon.getClass().isHidden() + " ("
                + anon.getClass().getName() + ")");
        System.out.println("  캡처 없는 람다를 두 번 만들면 같은 객체? " + (nonCapturing.get() == nonCapturing.get())
                + " | 변수를 캡처한 람다는? " + (capturing.get() == capturing.get()));
        System.out.println();
    }

    // ---------- ② 상태: sealed + record, 타입으로 막는 전이 ----------

    static void stateTypes() throws Exception {
        System.out.println("② 상태 — sealed + record로 상태마다 다른 데이터와 허용된 동작만");
        String model = """
                sealed interface Order permits Created, Paid, Shipped { }
                record Created(String id) implements Order { Paid pay(String paymentId) { return new Paid(id, paymentId); } }
                record Paid(String id, String paymentId) implements Order { Shipped ship(String trackingNo) { return new Shipped(id, paymentId, trackingNo); } }
                record Shipped(String id, String paymentId, String trackingNo) implements Order { }
                """;
        String ok = model + """
                public class T1 { public static void main(String[] a) {
                    Order o = new Created("o-7").pay("PAY-1").ship("TRK-9");
                    String msg = switch (o) {
                        case Created c -> c.id() + " 결제 대기";
                        case Paid p -> p.id() + " 결제됨(" + p.paymentId() + ")";
                        case Shipped(var id, var pay, var trk) -> id + " 출고됨, 운송장 " + trk;
                    };
                    System.out.print(msg); } }
                """;
        String bad = model + """
                public class T2 { public static void main(String[] a) {
                    Shipped s = new Created("o-8").ship("TRK-1"); } }
                """;
        Path d1 = compile("t1", "T1", ok);
        System.out.println("  정상 흐름 Created → pay → ship → " + runMain(d1, "T1"));
        System.out.println("  결제 전 출고 new Created(..).ship(..) → 컴파일 오류: " + errors("t2", "T2", bad));
        System.out.println();
    }

    // ---------- ③ 방문자 vs sealed + 패턴 switch ----------

    sealed interface Shape permits Circle, Square, Rect { }
    record Circle(double r) implements Shape { }
    record Square(double side) implements Shape { }
    record Rect(double w, double h) implements Shape { }

    interface ShapeVisitor<R> { R circle(Circle c); R square(Square s); R rect(Rect r); }

    static double accept(Shape s, ShapeVisitor<Double> v) {   // 고전 방문자의 이중 디스패치를 흉내(레코드에 accept를 두는 대신)
        if (s instanceof Circle c) return v.circle(c);
        if (s instanceof Square q) return v.square(q);
        return v.rect((Rect) s);
    }

    static final ShapeVisitor<Double> AREA = new ShapeVisitor<>() {
        public Double circle(Circle c) { return Math.PI * c.r() * c.r(); }
        public Double square(Square s) { return s.side() * s.side(); }
        public Double rect(Rect r) { return r.w() * r.h(); }
    };

    static double areaSwitch(Shape s) {
        return switch (s) {
            case Circle c -> Math.PI * c.r() * c.r();
            case Square q -> q.side() * q.side();
            case Rect(double w, double h) -> w * h;
        };
    }

    interface Poly { double area(); }
    record PCircle(double r) implements Poly { public double area() { return Math.PI * r * r; } }
    record PSquare(double side) implements Poly { public double area() { return side * side; } }
    record PRect(double w, double h) implements Poly { public double area() { return w * h; } }

    static void visitorVsSwitch() throws Exception {
        System.out.println("③ 방문자 vs sealed + 패턴 switch — 새 종류를 추가하면 컴파일러가 알려 주나");
        String sealedBase = """
                sealed interface Item permits Product, Bundle, Coupon { }
                record Product(long price) implements Item { }
                record Bundle(java.util.List<Item> items) implements Item { }
                record Coupon(long off) implements Item { }
                public class V1 { static long total(Item i) { return switch (i) {
                    case Product p -> p.price();
                    case Bundle b -> b.items().stream().mapToLong(V1::total).sum();
                }; } public static void main(String[] a) { } }
                """;
        System.out.println("  sealed에 Coupon을 추가하고 switch는 그대로 → " + errors("v1", "V1", sealedBase));
        String visitorBase = """
                interface Item { <R> R accept(Visitor<R> v); }
                interface Visitor<R> { R product(Product p); R bundle(Bundle b); R coupon(Coupon c); }
                record Product(long price) implements Item { public <R> R accept(Visitor<R> v) { return v.product(this); } }
                record Bundle(java.util.List<Item> items) implements Item { public <R> R accept(Visitor<R> v) { return v.bundle(this); } }
                record Coupon(long off) implements Item { public <R> R accept(Visitor<R> v) { return v.coupon(this); } }
                class Total implements Visitor<Long> {
                    public Long product(Product p) { return p.price(); }
                    public Long bundle(Bundle b) { return b.items().stream().mapToLong(i -> i.accept(this)).sum(); } }
                class Count implements Visitor<Integer> {
                    public Integer product(Product p) { return 1; }
                    public Integer bundle(Bundle b) { return b.items().stream().mapToInt(i -> i.accept(this)).sum(); } }
                public class V2 { public static void main(String[] a) { } }
                """;
        System.out.println("  방문자 인터페이스에 coupon()을 추가 → " + errors("v2", "V2", visitorBase));

        int n = 3_000_000;
        Shape[] shapes = new Shape[n];
        Poly[] polys = new Poly[n];
        for (int i = 0; i < n; i++) {
            int k = (i * 7 + i / 3) % 3;
            shapes[i] = k == 0 ? new Circle(1 + i % 5) : k == 1 ? new Square(1 + i % 7) : new Rect(1 + i % 3, 2 + i % 4);
            polys[i] = k == 0 ? new PCircle(1 + i % 5) : k == 1 ? new PSquare(1 + i % 7) : new PRect(1 + i % 3, 2 + i % 4);
        }
        long[] best = {Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE};
        double[] sums = new double[3];
        for (int round = 0; round < 8; round++) {
            long t0 = System.nanoTime();
            double s0 = 0;
            for (Poly p : polys) s0 += p.area();
            long t1 = System.nanoTime();
            double s1 = 0;
            for (Shape s : shapes) s1 += accept(s, AREA);
            long t2 = System.nanoTime();
            double s2 = 0;
            for (Shape s : shapes) s2 += areaSwitch(s);
            long t3 = System.nanoTime();
            best[0] = Math.min(best[0], t1 - t0);
            best[1] = Math.min(best[1], t2 - t1);
            best[2] = Math.min(best[2], t3 - t2);
            sums[0] = s0; sums[1] = s1; sums[2] = s2;
        }
        System.out.printf("  도형 300만 개 넓이 합(8번 중 최솟값, 개당 ns): 다형 메서드 %.2f | 방문자 %.2f | 패턴 switch %.2f (합이 같은가? %s)%n",
                best[0] / (double) n, best[1] / (double) n, best[2] / (double) n, sums[0] == sums[1] && sums[1] == sums[2]);
        System.out.println();
    }

    // ---------- ④ 커맨드를 데이터로 ----------

    sealed interface Cmd permits Insert, Delete { }
    record Insert(int at, String text) implements Cmd { }
    record Delete(int from, int to) implements Cmd { }

    static String apply(String doc, Cmd c) {
        return switch (c) {
            case Insert(int at, String text) -> doc.substring(0, at) + text + doc.substring(at);
            case Delete(int from, int to) -> doc.substring(0, from) + doc.substring(to);
        };
    }

    static String encode(Cmd c) {
        return switch (c) {
            case Insert(int at, String text) -> "I|" + at + "|" + text;
            case Delete(int from, int to) -> "D|" + from + "|" + to;
        };
    }

    static Cmd decode(String line) {
        String[] f = line.split("\\|", 3);
        return switch (f[0]) {
            case "I" -> new Insert(Integer.parseInt(f[1]), f[2]);
            case "D" -> new Delete(Integer.parseInt(f[1]), Integer.parseInt(f[2]));
            default -> throw new IllegalArgumentException("모르는 명령: " + line);
        };
    }

    static void commandAsData() throws IOException {
        System.out.println("④ 커맨드 — 행동이 아니라 데이터(record)로: 저장·비교·재생");
        List<Cmd> journal = List.of(new Insert(0, "자바 공장"), new Insert(2, " 올인원"), new Delete(0, 3));
        String doc = "";
        for (Cmd c : journal) doc = apply(doc, c);
        Path log = W.resolve("journal.txt");
        Files.write(log, journal.stream().map(ModernLab::encode).toList(), StandardCharsets.UTF_8);
        List<Cmd> back = Files.readAllLines(log, StandardCharsets.UTF_8).stream().map(ModernLab::decode).toList();
        String doc2 = "";
        for (Cmd c : back) doc2 = apply(doc2, c);
        System.out.println("  결과 '" + doc + "' | 파일에 쓴 기록 " + Files.readAllLines(log, StandardCharsets.UTF_8)
                + " | 되읽은 명령 목록이 같은가(record equals)? " + journal.equals(back) + " | 재생 결과 '" + doc2 + "'");
        System.out.println();
    }

    // ---------- ⑤ 데코레이터·책임 연쇄를 함수 합성으로 ----------

    static void composition() {
        System.out.println("⑤ 데코레이터·책임 연쇄 → 함수 합성");
        UnaryOperator<String> trim = String::strip;
        UnaryOperator<String> lower = s -> s.toLowerCase(Locale.ROOT);
        UnaryOperator<String> nfc = s -> Normalizer.normalize(s, Normalizer.Form.NFC);
        Function<String, String> normalize = trim.andThen(lower).andThen(nfc);
        String input = "  KIM@Example.COM ";
        System.out.println("  trim.andThen(lower).andThen(nfc)(\"" + input + "\") → \"" + normalize.apply(input) + "\"");
        Function<Integer, Integer> plus1 = x -> x + 1, times10 = x -> x * 10;
        System.out.println("  plus1.andThen(times10)(5) = " + plus1.andThen(times10).apply(5)
                + " | plus1.compose(times10)(5) = " + plus1.compose(times10).apply(5) + " ← 순서가 반대");
        List<Function<String, String>> rules = List.of(
                s -> s.isBlank() ? "빈 값" : null,
                s -> s.length() > 10 ? "10자 넘음" : null,
                s -> s.chars().allMatch(Character::isLetterOrDigit) ? null : "특수 문자");
        for (String v : List.of("kim01", "", "kim_01", "abcdefghijk!")) {
            String why = rules.stream().map(r -> r.apply(v)).filter(r -> r != null).findFirst().orElse("통과");
            System.out.print("  검증 체인(\"" + v + "\") → " + why);
        }
        System.out.println();
        System.out.println();
    }

    // ---------- ⑥ 빌더·값 객체를 record로 ----------

    record Money(long won) {
        Money {
            if (won < 0) throw new IllegalArgumentException("음수 금액: " + won);
        }
        Money plus(Money o) { return new Money(Math.addExact(won, o.won)); }
    }

    record Shipment(String to, Money fee, boolean express, List<String> tags) {
        Shipment {
            to = to.strip();
            tags = List.copyOf(tags);
        }
        Shipment withExpress(boolean e) { return new Shipment(to, e ? fee.plus(new Money(2_500)) : fee, e, tags); }
        Shipment withTag(String t) {
            List<String> n = new ArrayList<>(tags);
            n.add(t);
            return new Shipment(to, fee, express, n);
        }
    }

    static void values() {
        System.out.println("⑥ 빌더·프로토타입 → record + with 메서드(불변 값의 복사 수정)");
        List<String> tags = new ArrayList<>(List.of("일반"));
        Shipment base = new Shipment("  서울 공장  ", new Money(3_000), false, tags);
        tags.add("몰래 추가");
        Shipment fast = base.withExpress(true).withTag("긴급");
        System.out.println("  base " + base);
        System.out.println("  fast " + fast + " | base는 그대로? " + base.tags().equals(List.of("일반"))
                + " | 같은 값이면 equals? " + base.equals(new Shipment("서울 공장", new Money(3_000), false, List.of("일반"))));
        try { new Money(-1); } catch (IllegalArgumentException e) { System.out.println("  new Money(-1) → " + e.getMessage()); }
    }

    // ---------- 도우미 ----------

    static final class Src extends SimpleJavaFileObject {
        final String code;
        Src(String name, String code) { super(Path.of(name + ".java").toUri(), JavaFileObject.Kind.SOURCE); this.code = code; }
        @Override public CharSequence getCharContent(boolean b) { return code; }
    }

    static List<String> diagnostics(Path dir, String cls, String src) throws IOException {
        Files.createDirectories(dir);
        DiagnosticCollector<JavaFileObject> dc = new DiagnosticCollector<>();
        try (StandardJavaFileManager fm = JAVAC.getStandardFileManager(dc, Locale.ROOT, StandardCharsets.UTF_8)) {
            JAVAC.getTask(null, fm, dc, List.of("-d", dir.toString(), "-proc:none"), null, List.of(new Src(cls, src))).call();
        }
        return dc.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(d -> d.getMessage(Locale.ROOT).lines().findFirst().orElse("")).toList();
    }

    static Path compile(String dirName, String cls, String src) throws IOException {
        Path dir = W.resolve(dirName);
        List<String> errs = diagnostics(dir, cls, src);
        if (!errs.isEmpty()) throw new IllegalStateException(errs.toString());
        return dir;
    }

    static String errors(String dirName, String cls, String src) throws IOException {
        List<String> errs = diagnostics(W.resolve(dirName), cls, src);
        return errs.size() + "개 " + errs;
    }

    static String runMain(Path dir, String cls) throws Exception {
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        Process p = new ProcessBuilder(javaBin, "-Dstdout.encoding=UTF-8", "-cp", dir.toString(), cls).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
                .filter(l -> !l.startsWith("Picked up")).reduce("", (a, b) -> a + b).strip();
        p.waitFor();
        return out;
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

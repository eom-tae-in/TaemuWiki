import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** 25-09 계층과 도메인 모델링 — 의존 방향을 재고, 포트·어댑터를 바꿔 끼우고, 모델이 규칙을 지키는지 봐요. 파일은 work/에만. */
public class ArchLab {
    static final Path W = Path.of("work");
    static final JavaCompiler JAVAC = ToolProvider.getSystemJavaCompiler();

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            layerRules();
            moduleEnforcement();
            portsAndAdapters();
            anemicVsRich();
        } finally {
            clean();
        }
    }

    // ---------- ① 계층 규칙을 클래스 파일로 검사 ----------

    static final Map<String, String> GOOD = new LinkedHashMap<>();
    static final Map<String, String> BAD = new LinkedHashMap<>();

    static {
        GOOD.put("shop/domain/Order.java", """
                package shop.domain;
                public final class Order {
                    private final String id; private long total;
                    public Order(String id) { this.id = id; }
                    public void add(long won) { if (won <= 0) throw new IllegalArgumentException("금액"); total += won; }
                    public String id() { return id; } public long total() { return total; }
                }
                """);
        GOOD.put("shop/domain/OrderRepository.java", """
                package shop.domain;
                public interface OrderRepository { void save(Order o); java.util.Optional<Order> find(String id); }
                """);
        GOOD.put("shop/app/PlaceOrder.java", """
                package shop.app;
                import shop.domain.*;
                public final class PlaceOrder {
                    private final OrderRepository repo;
                    public PlaceOrder(OrderRepository repo) { this.repo = repo; }
                    public String place(String id, long won) { Order o = new Order(id); o.add(won); repo.save(o); return o.id(); }
                }
                """);
        GOOD.put("shop/infra/JdbcOrderRepository.java", """
                package shop.infra;
                import shop.domain.*;
                public final class JdbcOrderRepository implements OrderRepository {
                    private final java.util.Map<String, Order> rows = new java.util.HashMap<>();   // 실습에선 DB 대신 지도
                    public void save(Order o) { rows.put(o.id(), o); }
                    public java.util.Optional<Order> find(String id) { return java.util.Optional.ofNullable(rows.get(id)); }
                    public static java.sql.Timestamp now() { return new java.sql.Timestamp(0); }
                }
                """);
        GOOD.put("shop/web/OrderController.java", """
                package shop.web;
                import shop.app.PlaceOrder;
                public final class OrderController {
                    private final PlaceOrder placeOrder;
                    public OrderController(PlaceOrder p) { this.placeOrder = p; }
                    public String post(String id, String won) { return "201 " + placeOrder.place(id, Long.parseLong(won)); }
                }
                """);
        BAD.putAll(GOOD);
        BAD.put("shop/domain/Order.java", """
                package shop.domain;
                import shop.infra.JdbcOrderRepository;
                public final class Order {
                    private final String id; private long total; private java.sql.Timestamp createdAt;
                    public Order(String id) { this.id = id; this.createdAt = JdbcOrderRepository.now(); }   // 도메인이 인프라를 앎
                    public void add(long won) { total += won; }
                    public String id() { return id; } public long total() { return total; }
                }
                """);
        BAD.put("shop/app/PlaceOrder.java", """
                package shop.app;
                import shop.domain.*;
                import shop.web.OrderController;
                public final class PlaceOrder {
                    private final OrderRepository repo;
                    public PlaceOrder(OrderRepository repo) { this.repo = repo; }
                    public String place(String id, long won) { Order o = new Order(id); o.add(won); repo.save(o); return o.id(); }
                    public static Class<?> caller() { return OrderController.class; }                         // 앱이 웹을 앎
                }
                """);
    }

    /** 허용: 안쪽(도메인)은 아무것도 모르고, 바깥이 안쪽을 알아요. */
    static final Map<String, Set<String>> ALLOWED = Map.of(
            "domain", Set.of(),
            "app", Set.of("domain"),
            "infra", Set.of("domain"),
            "web", Set.of("app", "domain"));

    static void layerRules() throws Exception {
        System.out.println("① 계층 규칙 — 컴파일된 클래스 파일(상수 풀·필드·메서드 타입)에서 의존을 읽어 검사(ClassFile API)");
        for (var entry : List.of(Map.entry("좋은 버전", GOOD), Map.entry("나쁜 버전", BAD))) {
            Path out = W.resolve(entry.getKey().equals("좋은 버전") ? "good" : "bad");
            List<String> errs = compileTree(out, entry.getValue(), List.of());
            if (!errs.isEmpty()) throw new IllegalStateException(errs.toString());
            Map<String, Set<String>> deps = dependencies(out);
            List<String> violations = new ArrayList<>();
            Set<String> javaDeps = new TreeSet<>();
            for (var d : deps.entrySet()) {
                String from = layer(d.getKey());
                for (String to : d.getValue()) {
                    if (to.startsWith("java/sql/") && from.equals("domain")) javaDeps.add(simple(d.getKey()) + " → " + to.replace('/', '.'));
                    if (!to.startsWith("shop/")) continue;
                    String toLayer = layer(to);
                    if (!toLayer.equals(from) && !ALLOWED.get(from).contains(toLayer))
                        violations.add(from + "." + simple(d.getKey()) + " → " + toLayer + "." + simple(to));
                }
            }
            System.out.println("  " + entry.getKey() + ": 계층 위반 " + violations.size() + "건 " + violations
                    + (javaDeps.isEmpty() ? "" : " | 도메인이 쓰는 JDBC 타입 " + javaDeps));
        }
        System.out.println();
    }

    static Map<String, Set<String>> dependencies(Path classes) throws IOException {
        Map<String, Set<String>> deps = new HashMap<>();
        try (Stream<Path> s = Files.walk(classes)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".class")).toList()) {
                ClassModel cm = ClassFile.of().parse(Files.readAllBytes(p));
                String self = cm.thisClass().asInternalName();
                Set<String> to = new TreeSet<>();
                for (PoolEntry e : cm.constantPool()) {                       // 코드가 직접 쓰는 클래스
                    if (e instanceof ClassEntry ce) addDep(to, self, ce.asInternalName());
                }
                for (var f : cm.fields()) addDesc(to, self, f.fieldTypeSymbol());   // 필드 타입
                for (var m : cm.methods()) {                                        // 매개변수·반환 타입
                    var mt = m.methodTypeSymbol();
                    addDesc(to, self, mt.returnType());
                    for (var param : mt.parameterList()) addDesc(to, self, param);
                }
                deps.put(self, to);
            }
        }
        return deps;
    }

    static void addDesc(Set<String> to, String self, java.lang.constant.ClassDesc d) {
        while (d.isArray()) d = d.componentType();
        if (d.isClassOrInterface()) addDep(to, self, d.descriptorString().substring(1, d.descriptorString().length() - 1));
    }

    static void addDep(Set<String> to, String self, String n) {
        if (n.startsWith("[")) return;
        String top = n.contains("$") ? n.substring(0, n.indexOf('$')) : n;
        if (!top.equals(self)) to.add(top);
    }

    static String layer(String internalName) { return internalName.split("/")[1]; }
    static String simple(String internalName) { return internalName.substring(internalName.lastIndexOf('/') + 1); }

    // ---------- ② 모듈로 강제 ----------

    static void moduleEnforcement() throws Exception {
        System.out.println("② 모듈 시스템으로 강제 — 도메인 모듈이 내보내지 않은 패키지를 웹 모듈이 쓰면");
        Map<String, String> files = new LinkedHashMap<>();
        files.put("shop.domain/module-info.java", "module shop.domain { exports shop.domain; }");
        files.put("shop.domain/shop/domain/Order.java", "package shop.domain; public final class Order { public long total() { return shop.domain.internal.Pricing.round(1234); } }");
        files.put("shop.domain/shop/domain/internal/Pricing.java", "package shop.domain.internal; public final class Pricing { public static long round(long w) { return w / 100 * 100; } }");
        files.put("shop.web/module-info.java", "module shop.web { requires shop.domain; }");
        files.put("shop.web/shop/web/Page.java", """
                package shop.web;
                public class Page {
                    long ok() { return new shop.domain.Order().total(); }
                    long sneaky() { return shop.domain.internal.Pricing.round(999); }   // 내보내지 않은 패키지
                }
                """);
        List<String> errs = compileTree(W.resolve("mods-out"), files, List.of("--module-source-path", W.resolve("mods-src").toString()));
        System.out.println("  컴파일 오류 " + errs.size() + "개 " + errs);
        System.out.println();
    }

    // ---------- ③ 포트와 어댑터 ----------

    record OrderLine(String sku, int qty, long unitPrice) {
        OrderLine {
            if (qty <= 0) throw new IllegalArgumentException("수량은 1 이상: " + qty);
        }
        long amount() { return qty * unitPrice; }
    }

    interface Orders {                     // 포트(도메인이 정한 저장 방법)
        void save(String id, List<OrderLine> lines);
        Optional<List<OrderLine>> load(String id);
    }

    static final class InMemoryOrders implements Orders {
        private final Map<String, List<OrderLine>> map = new HashMap<>();
        public void save(String id, List<OrderLine> lines) { map.put(id, List.copyOf(lines)); }
        public Optional<List<OrderLine>> load(String id) { return Optional.ofNullable(map.get(id)); }
    }

    static final class CsvFileOrders implements Orders {     // 어댑터 2: 파일
        private final Path dir;
        CsvFileOrders(Path dir) { this.dir = dir; }
        public void save(String id, List<OrderLine> lines) {
            try {
                Files.createDirectories(dir);
                Files.write(dir.resolve(id + ".csv"), lines.stream().map(l -> l.sku() + "," + l.qty() + "," + l.unitPrice()).toList(), StandardCharsets.UTF_8);
            } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
        }
        public Optional<List<OrderLine>> load(String id) {
            Path f = dir.resolve(id + ".csv");
            if (!Files.exists(f)) return Optional.empty();
            try {
                return Optional.of(Files.readAllLines(f, StandardCharsets.UTF_8).stream().map(s -> s.split(","))
                        .map(a -> new OrderLine(a[0], Integer.parseInt(a[1]), Long.parseLong(a[2]))).toList());
            } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
        }
    }

    /** 애플리케이션 서비스(유스케이스): 포트만 알아요. */
    record Checkout(Orders orders) {
        long reorder(String fromId, String newId) {
            List<OrderLine> lines = orders.load(fromId).orElseThrow(() -> new IllegalArgumentException("주문 없음: " + fromId));
            orders.save(newId, lines);
            return lines.stream().mapToLong(OrderLine::amount).sum();
        }
    }

    static void portsAndAdapters() {
        System.out.println("③ 포트와 어댑터(헥사고날) — 같은 유스케이스·같은 테스트를 어댑터만 바꿔서");
        for (Orders adapter : List.of(new InMemoryOrders(), new CsvFileOrders(W.resolve("orders")))) {
            adapter.save("o-1", List.of(new OrderLine("pen", 3, 1_000), new OrderLine("note", 2, 2_500)));
            Checkout c = new Checkout(adapter);
            long total = c.reorder("o-1", "o-2");
            boolean saved = adapter.load("o-2").map(l -> l.size() == 2).orElse(false);
            String missing;
            try { c.reorder("o-404", "o-3"); missing = "통과?!"; } catch (IllegalArgumentException e) { missing = e.getMessage(); }
            System.out.printf("  %-15s 재주문 합계 %d원, 새 주문 저장됨? %s, 없는 주문 → %s%n", adapter.getClass().getSimpleName(), total, saved, missing);
        }
        System.out.println();
    }

    // ---------- ④ 빈약한 모델 vs 풍부한 모델 ----------

    static final class AnemicOrder {           // 데이터만, 규칙은 서비스 곳곳에
        String status = "CREATED";
        long paid;
        long total = 30_000;
    }

    static final class RichOrder {             // 규칙을 객체가 지켜요
        enum Status { CREATED, PAID, SHIPPED }
        private Status status = Status.CREATED;
        private long paid;
        private final long total = 30_000;
        private final List<String> events = new ArrayList<>();

        void pay(long amount) {
            if (status != Status.CREATED) throw new IllegalStateException(status + " 상태에선 결제할 수 없어요");
            if (amount != total) throw new IllegalArgumentException("결제 금액 " + amount + " ≠ 주문 금액 " + total);
            paid = amount;
            status = Status.PAID;
            events.add("OrderPaid(" + amount + ")");
        }

        void ship() {
            if (status != Status.PAID) throw new IllegalStateException(status + " 상태에선 출고할 수 없어요");
            status = Status.SHIPPED;
            events.add("OrderShipped");
        }

        List<String> pullEvents() { List<String> e = List.copyOf(events); events.clear(); return e; }
        Status status() { return status; }
    }

    static void anemicVsRich() {
        System.out.println("④ 빈약한 모델 vs 풍부한 모델 — 다른 서비스가 실수로 바로 출고하면");
        AnemicOrder a = new AnemicOrder();
        a.status = "SHIPPED";                   // 배송 서비스가 결제 확인 없이
        System.out.println("  빈약한 모델: status=" + a.status + ", paid=" + a.paid + " ← 결제 없이 출고된 주문이 만들어짐");
        RichOrder r = new RichOrder();
        String r1, r2;
        try { r.ship(); r1 = "출고됨?!"; } catch (IllegalStateException e) { r1 = e.getMessage(); }
        try { r.pay(10_000); r2 = "결제됨?!"; } catch (IllegalArgumentException e) { r2 = e.getMessage(); }
        r.pay(30_000);
        r.ship();
        System.out.println("  풍부한 모델: 바로 출고 → " + r1 + " | 금액 틀린 결제 → " + r2 + " | 정상 흐름 → " + r.status()
                + ", 도메인 이벤트 " + r.pullEvents());
    }

    // ---------- 도우미 ----------

    static List<String> compileTree(Path out, Map<String, String> files, List<String> extra) throws IOException {
        boolean modules = !extra.isEmpty();
        Path src = modules ? W.resolve("mods-src") : out.resolveSibling(out.getFileName() + "-src");
        List<Path> paths = new ArrayList<>();
        for (var f : files.entrySet()) {
            Path p = src.resolve(f.getKey());
            Files.createDirectories(p.getParent());
            Files.writeString(p, f.getValue());
            paths.add(p);
        }
        Files.createDirectories(out);
        DiagnosticCollector<JavaFileObject> dc = new DiagnosticCollector<>();
        List<String> opts = new ArrayList<>(List.of("-d", out.toString(), "-proc:none", "-encoding", "UTF-8"));
        opts.addAll(extra);
        try (StandardJavaFileManager fm = JAVAC.getStandardFileManager(dc, Locale.ROOT, StandardCharsets.UTF_8)) {
            JAVAC.getTask(null, fm, dc, opts, null, fm.getJavaFileObjectsFromPaths(paths)).call();
        }
        return dc.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(d -> Path.of(d.getSource().getName()).getFileName() + ":" + d.getLineNumber() + " "
                        + d.getMessage(Locale.ROOT).lines().findFirst().orElse(""))
                .toList();
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

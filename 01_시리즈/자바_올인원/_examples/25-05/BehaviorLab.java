import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.AbstractList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/** 25-05 행위 패턴 — 객체들이 일을 나누고 알리고 넘기는 방법을 재 봐요. 파일은 work/에만 만들고 지워요. */
public class BehaviorLab {

    public static void main(String[] args) throws Exception {
        strategy();
        templateMethod();
        observer();
        command();
        state();
        chain();
        visitor();
    }

    // ---------- ① 전략 ----------

    record Order(String id, String customer, long amount, int priority) { }

    static void strategy() {
        System.out.println("① 전략 — 알고리즘을 객체로 바꿔 끼우기(Comparator)");
        List<Order> orders = new ArrayList<>(List.of(new Order("o1", "kim", 30_000, 2), new Order("o2", "lee", 12_000, 1),
                new Order("o3", "kim", 12_000, 3), new Order("o4", "park", 50_000, 1)));
        Map<String, Comparator<Order>> strategies = Map.of(
                "금액 큰 순", Comparator.comparingLong(Order::amount).reversed(),
                "우선순위 → 금액", Comparator.comparingInt(Order::priority).thenComparingLong(Order::amount),
                "고객 → id 역순", Comparator.comparing(Order::customer).thenComparing(Order::id, Comparator.reverseOrder()));
        for (String name : List.of("금액 큰 순", "우선순위 → 금액", "고객 → id 역순")) {
            orders.sort(strategies.get(name));
            System.out.println("  " + name + ": " + orders.stream().map(Order::id).toList());
        }
        List<Integer> nums = new ArrayList<>(List.of(Integer.MIN_VALUE, 5, -3, Integer.MAX_VALUE, 0));
        nums.sort((p, q) -> p - q);
        System.out.println("  뺄셈 비교자 (p, q) -> p - q 로 정렬: " + nums + " ← 넘침으로 순서가 깨짐");
        List<Integer> data = new ArrayList<>();
        long x = 12345;                                   // 직접 만든 선형 합동식으로 만든 고정 입력
        for (int i = 0; i < 500; i++) { x = (x * 1103515245 + 12345) & 0x7fffffff; data.add((int) (x % 50)); }
        try {
            data.sort((p, q) -> Math.abs(p - q) <= 3 ? 0 : Integer.compare(p, q));   // "3 이내면 같다"는 추이성이 없어요
            System.out.println("  '차이 3 이내면 같다' 비교자: 정렬됨");
        } catch (IllegalArgumentException e) {
            System.out.println("  '차이 3 이내면 같다' 비교자로 500개 정렬 → IllegalArgumentException: " + e.getMessage());
        }
        System.out.println();
    }

    // ---------- ② 템플릿 메서드 ----------

    /** AbstractList: get과 size 두 개만 채우면 나머지(반복자·contains·indexOf·subList·equals·hashCode·toString)가 따라와요. */
    static final class Squares extends AbstractList<Integer> {
        final int n;
        Squares(int n) { this.n = n; }
        @Override public Integer get(int i) { return i * i; }
        @Override public int size() { return n; }
    }

    abstract static class ReportTemplate {
        /** 템플릿 메서드: 순서는 고정(final), 단계는 하위 클래스가. */
        final String render() {
            StringBuilder sb = new StringBuilder();
            sb.append(header()).append(" | ");
            for (String line : body()) sb.append(line).append(", ");
            if (includeFooter()) sb.append("| ").append(footer());
            return sb.toString();
        }
        abstract String header();
        abstract List<String> body();
        boolean includeFooter() { return true; }       // 훅: 기본값이 있는 선택 단계
        String footer() { return "끝"; }
    }

    static final class SalesReport extends ReportTemplate {
        String header() { return "매출"; }
        List<String> body() { return List.of("월 1,200", "화 900"); }
        @Override boolean includeFooter() { return false; }
    }

    abstract static class Widget {
        Widget() { System.out.println("  부모 생성자에서 부른 describe() → " + describe()); }
        abstract String describe();
    }

    static final class Button extends Widget {
        private final String label;
        Button(String label) { super(); this.label = label; }
        String describe() { return "버튼[" + label + "]"; }
    }

    static void templateMethod() {
        System.out.println("② 템플릿 메서드 — 순서는 상위 클래스가, 단계는 하위 클래스가");
        Squares sq = new Squares(6);
        System.out.println("  get·size만 구현한 Squares(6) → " + sq + ", contains(16) " + sq.contains(16) + ", indexOf(25) "
                + sq.indexOf(25) + ", subList(2,4) " + sq.subList(2, 4) + ", equals(List.of(0,1,4,9,16,25)) "
                + sq.equals(List.of(0, 1, 4, 9, 16, 25)));
        System.out.println("  ReportTemplate.render() → " + new SalesReport().render());
        Button b = new Button("저장");
        System.out.println("  생성이 끝난 뒤 describe() → " + b.describe());
        System.out.println();
    }

    // ---------- ③ 옵저버 ----------

    static final class StockTicker {
        final List<Consumer<Integer>> listeners;
        StockTicker(List<Consumer<Integer>> impl) { listeners = impl; }
        void subscribe(Consumer<Integer> l) { listeners.add(l); }
        String publish(int price) {
            try {
                for (Consumer<Integer> l : listeners) l.accept(price);
                return "알림 완료";
            } catch (ConcurrentModificationException e) {
                return "ConcurrentModificationException";
            } catch (RuntimeException e) {
                return "리스너 예외로 중단: " + e.getMessage();
            }
        }
    }

    static void observer() {
        System.out.println("③ 옵저버 — 상태가 바뀌면 구독자에게 알리기");
        for (String kind : List.of("ArrayList", "CopyOnWriteArrayList")) {
            List<String> got = new ArrayList<>();
            StockTicker t = new StockTicker(kind.equals("ArrayList") ? new ArrayList<>() : new CopyOnWriteArrayList<>());
            t.subscribe(p -> got.add("A" + p));
            t.subscribe(p -> { got.add("B" + p); if (p > 100) t.subscribe(q -> got.add("새" + q)); });   // 알림 중에 구독 추가
            t.subscribe(p -> got.add("C" + p));
            String r1 = t.publish(120);
            String r2 = t.publish(90);
            System.out.printf("  %-20s 1차 %s, 2차 %s → 받은 순서 %s, 구독자 %d명%n", kind, r1, r2, got, t.listeners.size());
        }
        List<String> got = new ArrayList<>();
        StockTicker t = new StockTicker(new CopyOnWriteArrayList<>());
        t.subscribe(p -> got.add("A"));
        t.subscribe(p -> { throw new IllegalStateException("B가 터짐"); });
        t.subscribe(p -> got.add("C"));
        System.out.println("  한 구독자가 예외를 던지면 → " + t.publish(100) + ", 받은 구독자 " + got + " (C는 못 받음)");
        System.out.println();
    }

    // ---------- ④ 커맨드 ----------

    interface Command { void apply(StringBuilder doc); void undo(StringBuilder doc); }

    record Insert(int at, String text) implements Command {
        public void apply(StringBuilder d) { d.insert(at, text); }
        public void undo(StringBuilder d) { d.delete(at, at + text.length()); }
    }

    record Delete(int from, int to, String[] removed) implements Command {
        Delete(int from, int to) { this(from, to, new String[1]); }
        public void apply(StringBuilder d) { removed[0] = d.substring(from, to); d.delete(from, to); }
        public void undo(StringBuilder d) { d.insert(from, removed[0]); }
    }

    static final class Editor {
        final StringBuilder doc = new StringBuilder();
        final Deque<Command> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
        final List<Command> journal = new ArrayList<>();
        void run(Command c) { c.apply(doc); undo.push(c); redo.clear(); journal.add(c); }
        void undo() { Command c = undo.pop(); c.undo(doc); redo.push(c); journal.add(new Undo()); }
        void redo() { Command c = redo.pop(); c.apply(doc); undo.push(c); journal.add(new Redo()); }
    }

    record Undo() implements Command { public void apply(StringBuilder d) { } public void undo(StringBuilder d) { } }
    record Redo() implements Command { public void apply(StringBuilder d) { } public void undo(StringBuilder d) { } }

    static void command() {
        System.out.println("④ 커맨드 — 요청을 객체로: 되돌리기·다시 하기·기록 재생");
        Editor e = new Editor();
        e.run(new Insert(0, "자바 공장"));
        e.run(new Insert(2, " 올인원"));
        e.run(new Delete(0, 3));
        String s1 = e.doc.toString();
        e.undo();
        String s2 = e.doc.toString();
        e.undo();
        String s3 = e.doc.toString();
        e.redo();
        String s4 = e.doc.toString();
        System.out.println("  실행 3번 → '" + s1 + "' | 되돌리기 → '" + s2 + "' | 한 번 더 → '" + s3 + "' | 다시 하기 → '" + s4 + "'");
        Editor replay = new Editor();
        for (Command c : e.journal) {
            if (c instanceof Undo) replay.undo();
            else if (c instanceof Redo) replay.redo();
            else replay.run(c instanceof Delete d ? new Delete(d.from(), d.to()) : c);
        }
        System.out.println("  기록 " + e.journal.size() + "개를 새 편집기에 재생 → '" + replay.doc + "' (같은가? " + replay.doc.toString().equals(s4) + ")");
        System.out.println();
    }

    // ---------- ⑤ 상태 ----------

    enum OrderState {
        CREATED { OrderState next(String ev) { return switch (ev) { case "pay" -> PAID; case "cancel" -> CANCELLED; default -> reject(ev); }; } },
        PAID { OrderState next(String ev) { return switch (ev) { case "ship" -> SHIPPED; case "cancel" -> REFUNDED; default -> reject(ev); }; } },
        SHIPPED { OrderState next(String ev) { return ev.equals("deliver") ? DELIVERED : reject(ev); } },
        DELIVERED, CANCELLED, REFUNDED;

        OrderState next(String ev) { return reject(ev); }   // 끝 상태: 아무 사건도 못 받아요
        OrderState reject(String ev) { throw new IllegalStateException(name() + " 상태에서 '" + ev + "'는 할 수 없어요"); }
    }

    static void state() {
        System.out.println("⑤ 상태 — 상태마다 다르게 행동하는 객체(enum 상수별 메서드)");
        for (List<String> events : List.of(List.of("pay", "ship", "deliver"), List.of("pay", "cancel"), List.of("ship"),
                List.of("pay", "ship", "cancel"))) {
            OrderState s = OrderState.CREATED;
            StringBuilder path = new StringBuilder(s.name());
            try {
                for (String ev : events) { s = s.next(ev); path.append(" -").append(ev).append("→ ").append(s); }
            } catch (IllegalStateException ex) {
                path.append(" ✗ ").append(ex.getMessage());
            }
            System.out.println("  " + events + ": " + path);
        }
        System.out.println();
    }

    // ---------- ⑥ 책임 연쇄 ----------

    record Request(String user, String path, int recentCalls) { }

    interface Handler extends Function<Request, String> { }

    static Handler chain(List<Function<Handler, Handler>> layers, Handler last) {
        Handler h = last;
        for (int i = layers.size() - 1; i >= 0; i--) h = layers.get(i).apply(h);
        return h;
    }

    static void chain() {
        System.out.println("⑥ 책임 연쇄 — 처리할 수 있는 곳까지 넘기기(필터 체인)");
        List<String> trace = new ArrayList<>();
        Function<Handler, Handler> auth = next -> r -> { trace.add("auth"); return r.user() == null ? "401 로그인 필요" : next.apply(r); };
        Function<Handler, Handler> rate = next -> r -> { trace.add("rate"); return r.recentCalls() > 100 ? "429 너무 많아요" : next.apply(r); };
        Function<Handler, Handler> admin = next -> r -> { trace.add("admin"); return r.path().startsWith("/admin") && !r.user().equals("root") ? "403 권한 없음" : next.apply(r); };
        Handler app = r -> { trace.add("app"); return "200 " + r.path(); };
        Handler h = chain(List.of(auth, rate, admin), app);
        for (Request r : List.of(new Request("kim", "/orders", 3), new Request(null, "/orders", 3),
                new Request("kim", "/orders", 500), new Request("kim", "/admin/users", 3))) {
            trace.clear();
            String res = h.apply(r);
            System.out.printf("  %-38s → %-12s 거친 곳 %s%n", r, res, trace);
        }
        System.out.println();
    }

    // ---------- ⑦ 방문자 ----------

    static void visitor() throws IOException {
        System.out.println("⑦ 방문자 — 구조는 그대로, 하는 일만 바꿔 끼우기(Files.walkFileTree의 FileVisitor)");
        Path w = Path.of("work");
        clean(w);
        try {
            for (String f : List.of("src/A.java", "src/B.java", "src/util/C.java", "build/A.class", "build/B.class", "README.md"))
                Files.createDirectories(w.resolve(f).getParent());
            for (String f : List.of("src/A.java", "src/B.java", "src/util/C.java", "build/A.class", "build/B.class", "README.md"))
                Files.writeString(w.resolve(f), "x".repeat(f.length()));
            List<String> javaFiles = new ArrayList<>();
            long[] bytes = {0};
            Files.walkFileTree(w, new SimpleFileVisitor<>() {
                @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) {
                    return d.getFileName().toString().equals("build") ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                    bytes[0] += a.size();
                    if (f.toString().endsWith(".java")) javaFiles.add(w.relativize(f).toString());
                    return FileVisitResult.CONTINUE;
                }
            });
            javaFiles.sort(null);
            System.out.println("  방문자 1(build 건너뛰기, .java 모으기) → " + javaFiles + ", 본 파일 크기 합 " + bytes[0] + "바이트");
            List<String> firstClass = new ArrayList<>();
            Files.walkFileTree(w, new SimpleFileVisitor<>() {
                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                    if (f.toString().endsWith(".class")) { firstClass.add(f.getFileName().toString()); return FileVisitResult.TERMINATE; }
                    return FileVisitResult.CONTINUE;
                }
            });
            System.out.println("  방문자 2(첫 .class를 찾으면 멈추기) → 찾은 것 " + firstClass.size() + "개 (TERMINATE)");
        } finally {
            clean(w);
        }
    }

    static void clean(Path w) throws IOException {
        if (!Files.exists(w)) return;
        try (var s = Files.walk(w)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

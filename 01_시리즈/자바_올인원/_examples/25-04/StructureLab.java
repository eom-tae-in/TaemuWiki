import java.lang.management.ManagementFactory;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** 25-04 구조 패턴 — 감싸는 모양은 같고 의도가 다른 패턴들을 재 봐요. */
public class StructureLab {

    public static void main(String[] args) throws Exception {
        adapters();
        decorators();
        proxies();
        facade();
        composite();
        flyweight();
    }

    // ---------- ① 어댑터 ----------

    /** 고칠 수 없는 옛 결제 모듈: 금액을 int(원)로, 결과를 숫자 코드로 줘요. */
    static final class LegacyPayModule {
        int sendWon(int won, String cardNo) { return won > 0 && cardNo.length() == 16 ? 0 : 7; }
    }

    interface PaymentGateway { boolean pay(long won, String cardNo); }

    /** 어댑터: 새 인터페이스로 옛 모듈을 감싸 번역만 해요. */
    record LegacyPayAdapter(LegacyPayModule legacy) implements PaymentGateway {
        public boolean pay(long won, String cardNo) {
            return legacy.sendWon(Math.toIntExact(won), cardNo.replace("-", "")) == 0;
        }
    }

    static void adapters() {
        System.out.println("① 어댑터 — 모양이 다른 두 쪽을 이어 붙이기");
        PaymentGateway g = new LegacyPayAdapter(new LegacyPayModule());
        String overflow;
        try { g.pay(3_000_000_000L, "1234-5678-9012-3456"); overflow = "통과?!"; } catch (ArithmeticException e) { overflow = "ArithmeticException(" + e.getMessage() + ")"; }
        System.out.println("  옛 모듈을 새 인터페이스로: 12,000원 → " + g.pay(12_000, "1234-5678-9012-3456")
                + " | 30억 원(int 넘침) → " + overflow);
        String[] arr = {"a", "b", "c"};
        List<String> asList = Arrays.asList(arr);
        asList.set(0, "X");
        String add;
        try { asList.add("d"); add = "가능"; } catch (UnsupportedOperationException e) { add = "UOE"; }
        System.out.println("  Arrays.asList(배열) — set은 배열까지 바뀜: arr[0]=" + arr[0] + ", add → " + add
                + " | Arrays.asList(new int[]{1,2,3}).size() = " + Arrays.asList(new int[] {1, 2, 3}).size());
        Enumeration<String> legacy = new Vector<>(List.of("x", "y")).elements();
        Iterator<String> it = legacy.asIterator();
        StringBuilder sb = new StringBuilder();
        it.forEachRemaining(sb::append);
        System.out.println("  Enumeration.asIterator()(JDK 9) → " + sb + " | 거꾸로 Collections.list(Collections.enumeration(List.of(1, 2))) → "
                + Collections.list(Collections.enumeration(List.of(1, 2))));
        System.out.println();
    }

    // ---------- ② 데코레이터 ----------

    interface PriceService { long price(String sku); }

    /** 가끔 실패하는 느린 원본: 호출 횟수를 세요. 홀수 번째 호출은 실패해요. */
    static final class FlakyRemote implements PriceService {
        final AtomicInteger calls = new AtomicInteger();
        public long price(String sku) {
            int n = calls.incrementAndGet();
            if (n % 2 == 1) throw new IllegalStateException("일시 장애 #" + n);
            return sku.length() * 1_000L;
        }
    }

    record Retry(PriceService inner, int times) implements PriceService {
        public long price(String sku) {
            for (int i = 1; ; i++) {
                try { return inner.price(sku); } catch (IllegalStateException e) { if (i == times) throw e; }
            }
        }
    }

    static final class Cache implements PriceService {
        final PriceService inner;
        final Map<String, Long> map = new HashMap<>();
        Cache(PriceService inner) { this.inner = inner; }
        public long price(String sku) { return map.computeIfAbsent(sku, inner::price); }
    }

    static final class Logging implements PriceService {
        final PriceService inner;
        final List<String> log;
        Logging(PriceService inner, List<String> log) { this.inner = inner; this.log = log; }
        public long price(String sku) {
            try { long p = inner.price(sku); log.add("ok"); return p; }
            catch (RuntimeException e) { log.add("fail"); throw e; }
        }
    }

    static void decorators() {
        System.out.println("② 데코레이터 — 같은 인터페이스로 감싸 기능을 덧붙이기(순서가 결과를 바꿔요)");
        String[] skus = {"pen", "pen", "book", "pen", "book"};
        for (int variant = 0; variant < 2; variant++) {
            FlakyRemote remote = new FlakyRemote();
            List<String> log = new ArrayList<>();
            PriceService s = variant == 0
                    ? new Cache(new Retry(new Logging(remote, log), 3))
                    : new Logging(new Retry(new Cache(remote), 3), log);
            long sum = 0;
            for (String sku : skus) sum += s.price(sku);
            String shape = variant == 0 ? "Cache(Retry(Logging(원격)))" : "Logging(Retry(Cache(원격)))";
            System.out.printf("  %-28s 합계 %d원 | 원격 호출 %d번 | 로그 %s%n", shape, sum, remote.calls.get(), log);
        }
        List<String> src = new ArrayList<>(List.of("a"));
        List<String> ro = Collections.unmodifiableList(src);
        src.add("b");
        String roAdd;
        try { ro.add("c"); roAdd = "가능"; } catch (UnsupportedOperationException e) { roAdd = "UOE"; }
        System.out.println("  JDK의 데코레이터: unmodifiableList — 원본 변경이 보임 " + ro + ", 직접 추가 → " + roAdd
                + " | 감싼 클래스 " + ro.getClass().getSimpleName());
        System.out.println();
    }

    // ---------- ③ 프록시 ----------

    interface Report { String render(); int pages(); }

    static final class HeavyReport implements Report {
        static final AtomicInteger CREATED = new AtomicInteger();
        HeavyReport() { CREATED.incrementAndGet(); }   // 원래는 큰 파일을 읽는 비싼 생성
        public String render() { return "보고서(120쪽)"; }
        public int pages() { return 120; }
    }

    @SuppressWarnings("unchecked")
    static <T> T lazy(Class<T> type, Supplier<? extends T> factory, List<String> audit) {
        InvocationHandler h = new InvocationHandler() {
            T real;
            public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] a) throws Throwable {
                if (m.getDeclaringClass() == Object.class) return m.getName().equals("toString") ? "LazyProxy" : m.invoke(this, a);
                audit.add(m.getName());                               // 보호·기록 프록시 역할
                if (real == null) real = factory.get();               // 가상 프록시: 처음 쓸 때 생성
                return m.invoke(real, a);
            }
        };
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, h);
    }

    static void proxies() {
        System.out.println("③ 프록시 — 같은 인터페이스로 감싸 '접근'을 통제하기(지연 생성·기록)");
        List<String> audit = new ArrayList<>();
        Report r = lazy(Report.class, HeavyReport::new, audit);
        System.out.print("  프록시를 만든 직후 진짜 객체 생성 " + HeavyReport.CREATED.get() + "번");
        r.pages();
        r.render();
        r.render();
        System.out.println(" → 메서드 세 번 부른 뒤 " + HeavyReport.CREATED.get() + "번 | 기록 " + audit + " | 클래스 "
                + r.getClass().getSimpleName() + " (자세한 건 19-05)");
        System.out.println();
    }

    // ---------- ④ 퍼사드 ----------

    static final class Inventory { final Map<String, Integer> stock = new HashMap<>(Map.of("pen", 5)); boolean reserve(String s, int n) { return stock.merge(s, -n, Integer::sum) >= 0; } }
    static final class Billing { long charge(String sku, int n) { return 1_000L * n; } }
    static final class Shipping { String ship(String sku, int n) { return "운송장-" + sku + "-" + n; } }

    /** 퍼사드: 하위 시스템 셋을 "주문하기" 한 메서드로. */
    record OrderFacade(Inventory inv, Billing bill, Shipping ship) {
        String order(String sku, int n) {
            if (!inv.reserve(sku, n)) { inv.reserve(sku, -n); return "재고 부족"; }
            return bill.charge(sku, n) + "원 결제, " + ship.ship(sku, n);
        }
    }

    static void facade() {
        System.out.println("④ 퍼사드 — 복잡한 하위 시스템 앞에 단순한 창구 하나");
        OrderFacade f = new OrderFacade(new Inventory(), new Billing(), new Shipping());
        System.out.println("  order(pen, 3) → " + f.order("pen", 3) + " | order(pen, 3) 한 번 더 → " + f.order("pen", 3)
                + " | 남은 재고 " + f.inv().stock.get("pen"));
        System.out.println();
    }

    // ---------- ⑤ 컴포지트 ----------

    sealed interface Item permits Product, Bundle { }
    record Product(String name, long price) implements Item { }
    record Bundle(String name, List<Item> items, int discountPercent) implements Item { }

    static long totalRecursive(Item i) {
        return switch (i) {
            case Product p -> p.price();
            case Bundle b -> {
                long sum = 0;
                for (Item c : b.items()) sum += totalRecursive(c);
                yield sum * (100 - b.discountPercent()) / 100;
            }
        };
    }

    /** 깊이가 아주 깊어도 되는 반복 버전: 할인은 묶음 단위라 후위 순회로 계산해요. */
    static long totalIterative(Item root) {
        record Frame(Bundle b, int next, long sum) { }
        Deque<Frame> stack = new ArrayDeque<>();
        if (root instanceof Product p) return p.price();
        stack.push(new Frame((Bundle) root, 0, 0));
        long done = 0;
        boolean hasDone = false;
        while (!stack.isEmpty()) {
            Frame f = stack.pop();
            long sum = f.sum();
            if (hasDone) { sum += done; hasDone = false; }
            int i = f.next();
            boolean descended = false;
            while (i < f.b().items().size()) {
                Item c = f.b().items().get(i++);
                if (c instanceof Product p) sum += p.price();
                else { stack.push(new Frame(f.b(), i, sum)); stack.push(new Frame((Bundle) c, 0, 0)); descended = true; break; }
            }
            if (!descended) { done = sum * (100 - f.b().discountPercent()) / 100; hasDone = true; }
        }
        return done;
    }

    static final AtomicInteger DEPTH = new AtomicInteger();

    static long probeDepth(Item i, int d) {
        DEPTH.set(Math.max(DEPTH.get(), d));
        return switch (i) {
            case Product p -> p.price();
            case Bundle b -> { long s = 0; for (Item c : b.items()) s += probeDepth(c, d + 1); yield s; }
        };
    }

    static void composite() {
        System.out.println("⑤ 컴포지트 — 하나와 묶음을 같은 타입으로(sealed + record)");
        Item gift = new Bundle("선물 세트", List.of(new Product("펜", 3_000), new Product("노트", 5_000),
                new Bundle("미니 세트", List.of(new Product("지우개", 1_000), new Product("자", 1_000)), 50)), 10);
        System.out.println("  선물 세트 합계: 재귀 " + totalRecursive(gift) + "원, 반복 " + totalIterative(gift) + "원");
        Item deep = new Product("끝", 1);
        for (int i = 0; i < 100_000; i++) deep = new Bundle("b" + i, List.of(deep, new Product("p", 1)), 0);
        String rec;
        try { rec = totalRecursive(deep) + "원"; } catch (StackOverflowError e) { rec = "StackOverflowError"; }
        DEPTH.set(0);
        try { probeDepth(deep, 1); } catch (StackOverflowError e) { /* 얼마나 깊이 갔는지만 봐요 */ }
        System.out.println("  10만 단계로 겹친 묶음: 재귀 → " + rec + " (같은 모양의 재귀가 " + DEPTH.get() + "단계에서 멈춤), 반복 → "
                + totalIterative(deep) + "원");
        System.out.println();
    }

    // ---------- ⑥ 플라이웨이트 ----------

    record Style(String font, int size, int rgb) { }
    record Glyph(char ch, Style style) { }

    static final class StyleFactory {
        private final Map<Style, Style> pool = new HashMap<>();
        Style of(String font, int size, int rgb) { return pool.computeIfAbsent(new Style(font, size, rgb), s -> s); }
        int size() { return pool.size(); }
    }

    static void flyweight() {
        System.out.println("⑥ 플라이웨이트 — 바뀌지 않는 공통 상태를 나눠 쓰기(글자 100만 개, 글꼴 조합 3가지)");
        String[] fonts = {"맑은 고딕", "나눔명조", "D2Coding"};
        var mx = ManagementFactory.getMemoryMXBean();
        for (int round = 0; round < 2; round++) {
            for (int variant = 0; variant < 2; variant++) {
                System.gc();
                long before = mx.getHeapMemoryUsage().getUsed();
                StyleFactory factory = new StyleFactory();
                Glyph[] doc = new Glyph[1_000_000];
                for (int i = 0; i < doc.length; i++) {
                    int k = i % 3;
                    Style st = variant == 0 ? new Style(fonts[k], 12 + k, 0x222222 * k) : factory.of(fonts[k], 12 + k, 0x222222 * k);
                    doc[i] = new Glyph((char) ('가' + i % 100), st);
                }
                System.gc();
                long after = mx.getHeapMemoryUsage().getUsed();
                long distinct = Arrays.stream(doc).map(Glyph::style).distinct().count();
                java.util.Set<Style> ids = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                for (Glyph g : doc) ids.add(g.style());
                long identity = ids.size();
                if (round == 1) System.out.printf("  %-16s 남은 힙 약 %3d MB | Style 값 종류 %d, Style 객체 %s개%n",
                        variant == 0 ? "글자마다 new Style" : "StyleFactory로 공유", (after - before) >> 20, distinct,
                        String.format("%,d", identity));
                if (doc[0] == null) System.out.print("");
            }
        }
        System.out.println("  JDK의 플라이웨이트: Integer.valueOf(-128~127), Boolean.TRUE/FALSE, enum 상수, 문자열 리터럴(String Pool)");
    }
}

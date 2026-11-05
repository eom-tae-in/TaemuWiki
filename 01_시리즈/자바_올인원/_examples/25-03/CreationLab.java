import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.lang.reflect.Constructor;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IllformedLocaleException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.function.Supplier;

/** 25-03 생성 패턴 — 싱글톤 다섯 가지를 공격해 보고, 팩터리·빌더·프로토타입을 JDK 안에서 찾아봐요. */
public class CreationLab {
    static final StringBuilder LOG = new StringBuilder();

    // ---------- 싱글톤 다섯 가지 ----------

    static final class Eager implements Serializable {
        static { LOG.append("[Eager 클래스 초기화]"); }
        static final Eager INSTANCE = new Eager();
        private Eager() { LOG.append("[Eager 생성]"); }
        static Eager getInstance() { return INSTANCE; }
        static String version() { return "v1"; }   // 싱글톤과 상관없는 정적 메서드
    }

    static final class EagerSafe implements Serializable {
        static final EagerSafe INSTANCE = new EagerSafe();
        private EagerSafe() {
            if (INSTANCE != null) throw new IllegalStateException("이미 있어요");   // 리플렉션 방어
        }
        @Serial private Object readResolve() { return INSTANCE; }                 // 직렬화 방어
    }

    static final class SyncLazy {
        private static SyncLazy instance;
        private SyncLazy() { }
        static synchronized SyncLazy getInstance() {
            if (instance == null) instance = new SyncLazy();
            return instance;
        }
    }

    static final class DoubleChecked {
        private static volatile DoubleChecked instance;
        private DoubleChecked() { }
        static DoubleChecked getInstance() {
            DoubleChecked local = instance;          // volatile 읽기를 한 번으로
            if (local == null) {
                synchronized (DoubleChecked.class) {
                    local = instance;
                    if (local == null) instance = local = new DoubleChecked();
                }
            }
            return local;
        }
    }

    static final class Holder {
        static { LOG.append("[Holder 클래스 초기화]"); }
        private Holder() { LOG.append("[Holder 생성]"); }
        private static final class Lazy {
            static final Holder INSTANCE = new Holder();
        }
        static Holder getInstance() { return Lazy.INSTANCE; }
        static String version() { return "v1"; }
    }

    enum EnumSingleton { INSTANCE }

    static final class Naive {
        static final java.util.concurrent.atomic.AtomicInteger CREATED = new java.util.concurrent.atomic.AtomicInteger();
        private static Naive instance;
        private Naive() {
            CREATED.incrementAndGet();
            try { Thread.sleep(30); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        static Naive getInstance() {               // 동기화 없음
            if (instance == null) instance = new Naive();
            return instance;
        }
    }

    public static void main(String[] args) throws Exception {
        singletons();
        factories();
        builders();
        prototypes();
    }

    static void singletons() throws Exception {
        System.out.println("① 싱글톤 — 언제 만들어지나");
        LOG.setLength(0);
        Eager.version();
        System.out.println("  Eager.version()만 불러도     → " + LOG);
        LOG.setLength(0);
        Holder.version();
        System.out.print("  Holder.version()만 부르면    → " + LOG);
        LOG.setLength(0);
        Holder.getInstance();
        Holder.getInstance();
        System.out.println(" | getInstance() 두 번 → " + LOG);
        System.out.println();

        System.out.println("② 싱글톤 — 리플렉션과 직렬화로 두 번째 객체 만들기");
        System.out.println("  " + attack("Eager", Eager.INSTANCE, Eager.class));
        System.out.println("  " + attack("EagerSafe", EagerSafe.INSTANCE, EagerSafe.class));
        System.out.println("  " + attack("Holder", Holder.getInstance(), Holder.class));
        System.out.println("  " + attack("enum", EnumSingleton.INSTANCE, EnumSingleton.class));
        System.out.println();

        System.out.println("③ 싱글톤 — 동기화 없는 지연 생성에 스레드 8개가 동시에 들어오면(생성자에 30ms 지연)");
        for (int round = 1; round <= 3; round++) {
            Naive.CREATED.set(0);
            var f = Naive.class.getDeclaredField("instance");
            f.set(null, null);
            Set<Naive> seen = ConcurrentHashMap.newKeySet();
            CountDownLatch go = new CountDownLatch(1);
            List<Thread> ts = new ArrayList<>();
            for (int i = 0; i < 8; i++) ts.add(Thread.ofPlatform().start(() -> {
                try { go.await(); } catch (InterruptedException e) { return; }
                seen.add(Naive.getInstance());
            }));
            go.countDown();
            for (Thread t : ts) t.join();
            System.out.print("  " + round + "회: 생성자 " + Naive.CREATED.get() + "번, 서로 다른 객체 " + seen.size() + "개");
        }
        System.out.println();

        System.out.println("④ 싱글톤 — getInstance() 1억 번(경쟁 없음, 한 번당 ns)");
        long[] best = {Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE};
        for (int round = 0; round < 5; round++) {
            best[0] = Math.min(best[0], loopSync());
            best[1] = Math.min(best[1], loopDcl());
            best[2] = Math.min(best[2], loopHolder());
            best[3] = Math.min(best[3], loopEnum());
        }
        System.out.printf("  synchronized %.2f | 이중 검사(volatile) %.2f | 홀더 %.2f | enum %.2f%n",
                best[0] / 1e8, best[1] / 1e8, best[2] / 1e8, best[3] / 1e8);
        System.out.println();
    }

    // 호출 지점마다 한 종류만 부르도록 반복문을 따로 둬요(람다 하나로 돌리면 호출 지점이 여러 형태가 돼 측정이 흐려져요)
    static Object sink;

    static long loopSync() {
        long t0 = System.nanoTime();
        for (int i = 0; i < 100_000_000; i++) sink = SyncLazy.getInstance();
        return System.nanoTime() - t0;
    }

    static long loopDcl() {
        long t0 = System.nanoTime();
        for (int i = 0; i < 100_000_000; i++) sink = DoubleChecked.getInstance();
        return System.nanoTime() - t0;
    }

    static long loopHolder() {
        long t0 = System.nanoTime();
        for (int i = 0; i < 100_000_000; i++) sink = Holder.getInstance();
        return System.nanoTime() - t0;
    }

    static long loopEnum() {
        long t0 = System.nanoTime();
        for (int i = 0; i < 100_000_000; i++) sink = EnumSingleton.INSTANCE;
        return System.nanoTime() - t0;
    }

    static String attack(String name, Object instance, Class<?> type) {
        String reflect;
        try {
            Constructor<?> c = type.getDeclaredConstructors()[0];
            c.setAccessible(true);
            Object other = type.isEnum() ? c.newInstance("X", 9) : c.newInstance();
            reflect = "새 객체 생김(같은가? " + (other == instance) + ")";
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            reflect = cause.getClass().getSimpleName() + "(" + cause.getMessage() + ")";
        }
        String serial;
        if (instance instanceof Serializable) {
            try {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                try (ObjectOutputStream out = new ObjectOutputStream(bos)) { out.writeObject(instance); }
                Object back;
                try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bos.toByteArray()))) { back = in.readObject(); }
                serial = "되읽은 것이 같은 객체? " + (back == instance);
            } catch (Exception e) {
                serial = e.getClass().getSimpleName();
            }
        } else {
            serial = "직렬화 대상 아님";
        }
        return String.format("%-9s 리플렉션 → %s | 직렬화 → %s", name, reflect, serial);
    }

    // ---------- 팩터리 ----------

    interface Payment { String pay(long won); }

    record Card(String issuer) implements Payment {
        public String pay(long won) { return issuer + " 카드로 " + won + "원"; }
    }

    record Transfer(String bank) implements Payment {
        public String pay(long won) { return bank + " 계좌 이체 " + won + "원"; }
    }

    /** 등록형 팩터리: 새 결제 수단을 넣을 때 switch를 고치지 않아요. */
    static final class PaymentFactory {
        private final Map<String, Supplier<Payment>> registry = new LinkedHashMap<>();
        PaymentFactory register(String code, Supplier<Payment> s) { registry.put(code, s); return this; }
        Payment create(String code) {
            Supplier<Payment> s = registry.get(code);
            if (s == null) throw new IllegalArgumentException("모르는 결제 수단: " + code + " (가능: " + registry.keySet() + ")");
            return s.get();
        }
    }

    static void factories() {
        System.out.println("⑤ 팩터리 — 쓰는 쪽은 인터페이스만 알아요");
        PaymentFactory f = new PaymentFactory().register("card", () -> new Card("공장카드"))
                .register("transfer", () -> new Transfer("공장은행"));
        System.out.println("  " + f.create("card").pay(12_000) + " | " + f.create("transfer").pay(30_000));
        f.register("point", () -> won -> "포인트 " + won + "점 차감");
        System.out.println("  새 수단 등록(기존 코드 수정 없음) → " + f.create("point").pay(500));
        try { f.create("bitcoin"); } catch (IllegalArgumentException e) { System.out.println("  " + e.getMessage()); }
        System.out.println("  JDK의 팩터리: Locale.of(\"ko\",\"KR\") → " + Locale.of("ko", "KR") + " | java.text.NumberFormat.getCurrencyInstance(KOREA) → "
                + java.text.NumberFormat.getCurrencyInstance(Locale.KOREA).getClass().getSimpleName() + " | List.copyOf(가변) → "
                + List.copyOf(new ArrayList<>(List.of(1, 2, 3))).getClass().getSimpleName());
        System.out.println();
    }

    // ---------- 빌더 ----------

    static final class PizzaBean {                  // 자바빈즈 방식
        String size; boolean cheese; boolean pepperoni; int count = 1;
        void setSize(String s) { size = s; }
        void setCheese(boolean b) { cheese = b; }
        void setPepperoni(boolean b) { pepperoni = b; }
        void setCount(int c) { count = c; }
        int price() { return switch (size) { case "L" -> 20_000; case "M" -> 15_000; default -> 10_000; } * count; }
    }

    record Pizza(String size, boolean cheese, boolean pepperoni, int count) {
        Pizza {
            Objects.requireNonNull(size, "size");
            if (!Set.of("S", "M", "L").contains(size)) throw new IllegalArgumentException("size는 S·M·L: " + size);
            if (count < 1 || count > 20) throw new IllegalArgumentException("count는 1~20: " + count);
        }

        static Builder builder(String size) { return new Builder(size); }

        static final class Builder {
            private final String size;
            private boolean cheese, pepperoni;
            private int count = 1;
            private Builder(String size) { this.size = size; }
            Builder cheese() { cheese = true; return this; }
            Builder pepperoni() { pepperoni = true; return this; }
            Builder count(int n) { count = n; return this; }
            Pizza build() { return new Pizza(size, cheese, pepperoni, count); }
        }

        int price() { return switch (size) { case "L" -> 20_000; case "M" -> 15_000; default -> 10_000; } * count; }
    }

    static void builders() throws Exception {
        System.out.println("⑥ 빌더 — 자바빈즈 setter vs 빌더");
        PizzaBean bean = new PizzaBean();
        bean.setCheese(true);                       // size를 깜빡
        try {
            System.out.println("  자바빈즈: " + bean.price());
        } catch (NullPointerException e) {
            System.out.println("  자바빈즈: 만들 땐 조용, 쓸 때 NullPointerException(" + e.getMessage() + ")");
        }
        bean.setSize("L");
        bean.setCount(0);
        System.out.println("  자바빈즈: 수량 0도 그대로 → 가격 " + bean.price() + "원");
        Pizza p = Pizza.builder("L").cheese().count(2).build();
        System.out.println("  빌더: " + p + " → " + p.price() + "원");
        try { Pizza.builder("XL").build(); } catch (IllegalArgumentException e) { System.out.println("  빌더: build()에서 바로 " + e.getMessage()); }
        try { Pizza.builder("M").count(0).build(); } catch (IllegalArgumentException e) { System.out.println("  빌더: build()에서 바로 " + e.getMessage()); }
        try {
            new Locale.Builder().setLanguage("ko").setRegion("KOREA").build();
        } catch (IllformedLocaleException e) {
            System.out.println("  JDK Locale.Builder: setRegion(\"KOREA\") → IllformedLocaleException(" + e.getMessage() + ")");
        }
        Thread t = Thread.ofVirtual().name("worker-", 1).unstarted(() -> { });
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://shop.example.test/orders")).timeout(Duration.ofSeconds(3))
                .header("Accept", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build();
        System.out.println("  JDK 빌더: Thread.ofVirtual().name(\"worker-\", 1) → " + t.getName() + ", 가상? " + t.isVirtual()
                + " | HttpRequest → " + req.method() + " " + req.uri().getPath() + " " + req.timeout().orElseThrow());
        System.out.println();
    }

    // ---------- 프로토타입 ----------

    static final class Template implements Cloneable {
        String title;
        int[] margins = {10, 10, 10, 10};
        List<String> tags = new ArrayList<>(List.of("기본"));

        Template(String title) { this.title = title; }

        Template(Template src) {                    // 복사 생성자(깊은 복사)
            this.title = src.title;
            this.margins = src.margins.clone();
            this.tags = new ArrayList<>(src.tags);
        }

        @Override public Template clone() {
            try { return (Template) super.clone(); } catch (CloneNotSupportedException e) { throw new AssertionError(e); }
        }

        @Override public String toString() { return title + Arrays.toString(margins) + tags; }
    }

    static void prototypes() {
        System.out.println("⑦ 프로토타입 — 만들어 둔 객체를 복사해 새 객체를");
        Template base = new Template("견적서");
        Template shallow = base.clone();
        Template deep = new Template(base);
        shallow.title = "주문서";
        shallow.margins[0] = 30;
        shallow.tags.add("긴급");
        deep.margins[1] = 99;
        System.out.println("  clone()으로 복사한 뒤 복사본을 고치면 원본도? " + base + " ← 배열·리스트 공유(얕은 복사)");
        System.out.println("  복사 생성자 복사본만 고친 결과: " + deep + " | 원본 margins[1] 그대로 " + base.margins[1]);
        HttpRequest template = HttpRequest.newBuilder(URI.create("https://api.example.test/v1/items"))
                .header("Authorization", "Bearer lab-token").header("Accept", "application/json").header("X-Trace", "on").build();
        HttpRequest copy = HttpRequest.newBuilder(template, (name, value) -> !name.equalsIgnoreCase("Authorization"))
                .uri(URI.create("https://api.example.test/v1/public")).build();
        System.out.println("  JDK 16 HttpRequest.newBuilder(원본, 헤더 거르기) → " + copy.uri().getPath() + " " + copy.headers().map());
    }
}

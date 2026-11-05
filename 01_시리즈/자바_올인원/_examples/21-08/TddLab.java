import org.junit.*;
import org.junit.runner.*;
import org.junit.runner.notification.Failure;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

import static org.junit.Assert.*;

/**
 * 21-08 좋은 테스트 설계와 TDD — JUnit 4.13.2로
 *   ① TDD 한 바퀴씩: 빨강 → 초록 → 리팩터링 (배송비 규칙, 네 단계)
 *   ② 잠깐 기다리기(sleep)로 비동기 테스트 → 몇 번 실패하나 vs 신호 기다리기(latch)
 *   ③ 절대 실패하지 않는 테스트: catch가 실패까지 삼킴
 *   ④ 테스트 데이터 빌더: 읽히는 준비
 *   java -cp "junit-4.13.2.jar:hamcrest-core-1.3.jar" -Dstdout.encoding=UTF-8 TddLab.java
 */
public class TddLab {
    // ── ① 배송비 계산기의 네 버전(TDD로 자라난 순서) ────────────
    interface Shipping { long fee(long orderAmount, String region); }
    static Shipping impl;                                                     // 지금 단계의 구현
    static final Shipping V0 = (amt, r) -> { throw new UnsupportedOperationException("아직 없음"); };
    static final Shipping V1 = (amt, r) -> 3_000;                                                     // 가장 단순하게 초록
    static final Shipping V2 = (amt, r) -> amt >= 50_000 ? 0 : 3_000;                                 // 무료 배송 규칙
    static final Shipping V3 = (amt, r) -> amt >= 50_000 ? 0 : 3_000 + (r.equals("제주") ? 3_000 : 0); // 제주 추가
    static final Shipping V4 = new Shipping() {                                                       // 리팩터링: 규칙을 이름으로
        static final long BASE = 3_000, FREE_FROM = 50_000;
        static final Map<String, Long> REMOTE = Map.of("제주", 3_000L, "울릉", 5_000L);
        public long fee(long amt, String region) { return amt >= FREE_FROM ? 0 : BASE + REMOTE.getOrDefault(region, 0L); }
    };

    public static class ShippingTest {
        @Test public void t1_기본_배송비는_3000원() { assertEquals(3_000, impl.fee(10_000, "서울")); }
        @Test public void t2_5만원부터_무료() { assertEquals(0, impl.fee(50_000, "서울")); }
        @Test public void t2_49999원은_유료() { assertEquals(3_000, impl.fee(49_999, "서울")); }
        @Test public void t3_제주는_3000원_추가() { assertEquals(6_000, impl.fee(10_000, "제주")); }
        @Test public void t3_제주도_5만원부터_무료() { assertEquals(0, impl.fee(50_000, "제주")); }
    }

    static String run(Class<?> c, Predicate<String> methods) {
        Request r = Request.aClass(c).filterWith(new org.junit.runner.manipulation.Filter() {
            public boolean shouldRun(Description d) { return d.getMethodName() == null || methods.test(d.getMethodName()); }
            public String describe() { return "단계"; }
        });
        Result res = new JUnitCore().run(r);
        StringBuilder sb = new StringBuilder(String.format("실행 %d, 실패 %d", res.getRunCount(), res.getFailureCount()));
        for (Failure f : res.getFailures()) sb.append("  ✗ ").append(f.getDescription().getMethodName()).append(" (").append(f.getMessage()).append(")");
        return sb.toString();
    }

    // ── ② 비동기 테스트 ────────────────────────────────────
    static class Mailer {                                                       // 메일을 백그라운드로 보내는 대상
        final ExecutorService pool = Executors.newFixedThreadPool(2);
        final List<String> sent = new CopyOnWriteArrayList<>();
        long delayMs;
        void sendAsync(String to, Runnable onDone) {
            pool.submit(() -> { sleep(delayMs); sent.add(to); if (onDone != null) onDone.run(); });
        }
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    // ── ③ 절대 실패하지 않는 테스트 ──────────────────────────
    static void withdraw(long balance, long amount) { /* 버그: 잔액 부족을 검사하지 않음 */ }
    public static class SwallowTest {
        @Test public void 잔액_부족이면_예외_잘못된판() {
            try {
                withdraw(1_000, 5_000);
                fail("예외가 나야 함");
            } catch (Throwable expected) { /* 예외가 났으니 통과 */ }
        }
        @Test public void 잔액_부족이면_예외_올바른판() {
            assertThrows(IllegalStateException.class, () -> withdraw(1_000, 5_000));
        }
    }

    // ── ④ 테스트 데이터 빌더 ────────────────────────────────
    record Customer(String name, String grade, String region, boolean agreedMarketing) { }
    record Order(Customer customer, List<String> items, long amount, String coupon) { }
    static final class OrderBuilder {
        private Customer customer = new Customer("김자바", "NORMAL", "서울", false);
        private List<String> items = List.of("책");
        private long amount = 10_000;
        private String coupon = null;
        static OrderBuilder anOrder() { return new OrderBuilder(); }
        OrderBuilder vip() { customer = new Customer(customer.name(), "VIP", customer.region(), customer.agreedMarketing()); return this; }
        OrderBuilder in(String region) { customer = new Customer(customer.name(), customer.grade(), region, customer.agreedMarketing()); return this; }
        OrderBuilder amount(long a) { amount = a; return this; }
        Order build() { return new Order(customer, items, amount, coupon); }
    }

    public static void main(String[] a) throws Exception {
        System.out.println("① TDD 한 바퀴씩 — 테스트를 먼저 쓰고(빨강), 통과할 만큼만 짜고(초록), 다듬기(리팩터링)");
        Object[][] steps = {
                { "1 빨강: t1을 쓰고 아직 구현 없음", V0, (Predicate<String>) n -> n.startsWith("t1") },
                { "1 초록: 상수 3000을 돌려줌", V1, (Predicate<String>) n -> n.startsWith("t1") },
                { "2 빨강: 무료 배송 테스트 추가", V1, (Predicate<String>) n -> n.startsWith("t1") || n.startsWith("t2") },
                { "2 초록: 5만 원 규칙", V2, (Predicate<String>) n -> n.startsWith("t1") || n.startsWith("t2") },
                { "3 빨강: 제주 추가 배송비", V2, (Predicate<String>) n -> true },
                { "3 초록: 제주 분기", V3, (Predicate<String>) n -> true },
                { "4 리팩터링: 상수·표로 정리", V4, (Predicate<String>) n -> true } };
        for (Object[] s : steps) {
            impl = (Shipping) s[1];
            @SuppressWarnings("unchecked") Predicate<String> p = (Predicate<String>) s[2];
            System.out.printf("   %-32s → %s%n", s[0], run(ShippingTest.class, p));
        }

        System.out.println("\n② 비동기 테스트 200번 — 작업이 대개 20 ms, 가끔(5%) 80 ms 걸림");
        int runs = 200, sleepFails = 0, latchFails = 0;
        long sleepTotal = 0, latchTotal = 0;
        SplittableRandom rnd = new SplittableRandom(21);
        Mailer m = new Mailer();
        for (int i = 0; i < runs; i++) {
            long d = rnd.nextInt(100) < 5 ? 80 : 20;
            m.delayMs = d; m.sent.clear();
            long t = System.nanoTime();
            m.sendAsync("kim", null);
            sleep(50);                                                         // "충분하겠지"
            if (!m.sent.contains("kim")) sleepFails++;
            sleepTotal += System.nanoTime() - t;
            sleep(100);
            m.sent.clear();
            t = System.nanoTime();
            CountDownLatch done = new CountDownLatch(1);
            m.sendAsync("kim", done::countDown);
            boolean ok = done.await(2, TimeUnit.SECONDS);                     // 끝났다는 신호를 기다림 (상한은 넉넉히)
            if (!ok || !m.sent.contains("kim")) latchFails++;
            latchTotal += System.nanoTime() - t;
        }
        m.pool.shutdown();
        System.out.printf("   sleep(50) 후 확인 : 실패 %d / %d, 평균 %.1f ms%n", sleepFails, runs, sleepTotal / 1e6 / runs);
        System.out.printf("   완료 신호 기다림  : 실패 %d / %d, 평균 %.1f ms%n", latchFails, runs, latchTotal / 1e6 / runs);

        System.out.println("\n③ 절대 실패하지 않는 테스트 — withdraw()에 잔액 검사가 없는 버그");
        System.out.println("   " + run(SwallowTest.class, n -> true));

        System.out.println("\n④ 테스트 데이터 빌더 — 이 테스트에 중요한 것만 보이게");
        Order direct = new Order(new Customer("김자바", "VIP", "제주", false), List.of("책"), 10_000, null);
        Order built = OrderBuilder.anOrder().vip().in("제주").build();
        System.out.println("   생성자 직접: new Order(new Customer(\"김자바\", \"VIP\", \"제주\", false), List.of(\"책\"), 10_000, null)");
        System.out.println("   빌더:        anOrder().vip().in(\"제주\").build()");
        System.out.println("   같은 값인가: " + direct.equals(built));
    }
}

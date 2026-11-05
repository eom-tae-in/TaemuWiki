import java.lang.reflect.*;
import java.util.*;
import java.util.function.Predicate;

/**
 * 21-06 Mockito와 테스트 더블 — 목 프레임워크를 직접 만들어 보며 원리 이해하기
 *   ① 테스트 더블 다섯 가지   ② 미니 Mockito: when(...).thenReturn, verify, 기본 응답   ③ 인자 매처와 "마지막 호출" 스택
 *   ④ 스파이 함정: when(spy.x())는 진짜 메서드를 부른다   ⑤ 프록시로는 클래스를 목으로 못 만든다
 *   ⑥ 구현을 확인하는 테스트 vs 상태를 확인하는 테스트 — 리팩터링 후
 *   java -Dstdout.encoding=UTF-8 MockLab.java
 */
public class MockLab {
    // ── 테스트 대상 ────────────────────────────────────────
    public interface PaymentGateway { String charge(String orderId, long amount); boolean refund(String txId); List<String> history(String orderId); int fee(long amount); }
    public interface OrderRepo { void save(String orderId, String status); String status(String orderId); }
    public interface Notifier { void send(String to, String msg); }

    static class OrderService {
        final PaymentGateway pg; final OrderRepo repo; final Notifier notifier;
        OrderService(PaymentGateway pg, OrderRepo repo, Notifier n) { this.pg = pg; this.repo = repo; this.notifier = n; }
        String pay(String orderId, long amount) {
            String tx = pg.charge(orderId, amount);
            if (tx == null) { repo.save(orderId, "FAILED"); return "FAILED"; }
            repo.save(orderId, "PAID");
            notifier.send("kim", orderId + " 결제 완료");
            return tx;
        }
    }
    // 리팩터링판: 상태 저장을 한 번으로 합치고 알림 문구를 바꿈 (동작 = 같은 결과)
    static class OrderServiceV2 extends OrderService {
        OrderServiceV2(PaymentGateway pg, OrderRepo repo, Notifier n) { super(pg, repo, n); }
        @Override String pay(String orderId, long amount) {
            String tx = pg.charge(orderId, amount);
            repo.save(orderId, tx == null ? "FAILED" : "PAID");
            if (tx != null) notifier.send("kim", "[결제] " + orderId);
            return tx == null ? "FAILED" : tx;
        }
    }

    // ── ① 손으로 만든 더블들 ───────────────────────────────
    static class FakeRepo implements OrderRepo {                       // 페이크: 진짜처럼 동작하는 가벼운 구현
        final Map<String, String> db = new HashMap<>();
        public void save(String id, String s) { db.put(id, s); }
        public String status(String id) { return db.get(id); }
    }
    static class StubGateway implements PaymentGateway {               // 스텁: 정해진 답만
        public String charge(String o, long a) { return "TX-1"; }
        public boolean refund(String t) { return true; }
        public List<String> history(String o) { return List.of(); }
        public int fee(long a) { return 0; }
    }
    static class SpyNotifier implements Notifier {                     // 스파이(손수): 받은 호출을 기록
        final List<String> sent = new ArrayList<>();
        public void send(String to, String msg) { sent.add(to + ":" + msg); }
    }

    // ── ② ③ 미니 Mockito ─────────────────────────────────
    record Call(Object mock, Method m, Object[] args, List<Predicate<Object>> matchers) { }
    static final ThreadLocal<Call> LAST = new ThreadLocal<>();                       // Mockito도 "마지막 호출"을 스레드에 기억
    static final ThreadLocal<Deque<Predicate<Object>>> MATCHERS = ThreadLocal.withInitial(ArrayDeque::new);
    static final ThreadLocal<Object> VERIFYING = new ThreadLocal<>();

    static final class MockState {
        final List<Call> calls = new ArrayList<>();
        final List<Map.Entry<Call, List<Predicate<Object>>>> stubs = new ArrayList<>();
        final Map<Call, Object> answers = new HashMap<>();
        final Object real;                                                       // 스파이면 진짜 객체
        MockState(Object real) { this.real = real; }
    }
    static final Map<Object, MockState> STATE = new IdentityHashMap<>();

    @SuppressWarnings("unchecked")
    static <T> T mock(Class<T> type) { return make(type, null); }
    @SuppressWarnings("unchecked")
    static <T> T spy(Class<T> type, T real) { return make(type, real); }
    @SuppressWarnings("unchecked")
    static <T> T make(Class<T> type, Object real) {
        MockState st = new MockState(real);
        Object[] holder = new Object[1];
        InvocationHandler h = (proxy, m, args) -> {
            if (m.getDeclaringClass() == Object.class) return switch (m.getName()) {
                case "hashCode" -> System.identityHashCode(proxy); case "equals" -> proxy == args[0]; default -> "Mock(" + type.getSimpleName() + ")"; };
            Object[] a = args == null ? new Object[0] : args;
            List<Predicate<Object>> ms = new ArrayList<>(MATCHERS.get());
            MATCHERS.get().clear();
            if (!ms.isEmpty() && ms.size() != a.length)
                throw new IllegalStateException("인자 매처 오용: 인자 " + a.length + "개 중 매처 " + ms.size() + "개 — 모두 매처로 쓰거나 모두 값으로");
            if (ms.isEmpty()) for (Object x : a) ms.add(v -> Objects.equals(v, x));
            Call call = new Call(proxy, m, a, ms);
            if (VERIFYING.get() == proxy) {                                          // verify 모드: 기록에서 찾기
                VERIFYING.remove();
                long n = st.calls.stream().filter(c -> c.m().equals(m) && matches(ms, c.args())).count();
                if (n == 0) throw new AssertionError("호출되지 않음: " + m.getName() + Arrays.toString(a) + "\n 실제 호출: " + st.calls.stream().map(c -> c.m().getName() + Arrays.toString(c.args())).toList());
                return defaultFor(m.getReturnType());
            }
            st.calls.add(call);
            LAST.set(call);
            for (int i = st.stubs.size() - 1; i >= 0; i--) {                           // 나중에 등록한 스텁이 이김
                var e = st.stubs.get(i);
                if (e.getKey().m().equals(m) && matches(e.getValue(), a)) return st.answers.get(e.getKey());
            }
            if (st.real != null) return m.invoke(st.real, a);                         // 스파이: 진짜 메서드
            return defaultFor(m.getReturnType());
        };
        T proxy = (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, h);
        STATE.put(proxy, st);
        return proxy;
    }
    static boolean matches(List<Predicate<Object>> ms, Object[] a) {
        if (ms.size() != a.length) return false;
        for (int i = 0; i < a.length; i++) if (!ms.get(i).test(a[i])) return false;
        return true;
    }
    static Object defaultFor(Class<?> t) {                                           // Mockito RETURNS_DEFAULTS와 같은 생각
        if (t == boolean.class) return false;
        if (t == int.class) return 0;                    // 삼항 연산자로 줄이면 숫자 승격으로 전부 long이 됨 (03-05)
        if (t == long.class) return 0L;
        if (t == short.class) return (short) 0;
        if (t == byte.class) return (byte) 0;
        if (t == double.class) return 0.0; if (t == float.class) return 0f; if (t == char.class) return '\0';
        if (t == List.class) return List.of(); if (t == Optional.class) return Optional.empty();
        return null;
    }
    record Stubbing<T>(Call call, List<Predicate<Object>> matchers) {
        void thenReturn(T value) { STATE.get(call.mock()).stubs.add(Map.entry(call, matchers)); STATE.get(call.mock()).answers.put(call, value); }
    }
    static <T> Stubbing<T> when(T ignoredReturnValue) {                               // 인자는 버림 — 진짜 정보는 LAST에
        Call c = LAST.get();
        if (c == null) throw new IllegalStateException("when() 안에서 목의 메서드를 부르지 않음");
        LAST.remove();
        MockState st = STATE.get(c.mock());
        st.calls.remove(st.calls.size() - 1);                                         // 스텁 등록용 호출은 기록에서 뺌
        return new Stubbing<>(c, c.matchers());                                        // 호출 때 쓰인 매처(또는 값 비교)를 그대로
    }
    static <T> T verify(T mock) { VERIFYING.set(mock); return mock; }
    static <T> T any() { MATCHERS.get().add(v -> true); return null; }               // 매처는 스택에 쌓고 가짜 값(null) 반환
    static long anyLong() { MATCHERS.get().add(v -> true); return 0; }
    static <T> T eq(T value) { MATCHERS.get().add(v -> Objects.equals(v, value)); return value; }

    static String attempt(Runnable r) {
        try { r.run(); return "통과"; }
        catch (Throwable t) { MATCHERS.get().clear(); LAST.remove(); VERIFYING.remove(); return t.getClass().getSimpleName() + ": " + t.getMessage().replace("\n", " ⏎"); }
    }

    public static void main(String[] a) {
        System.out.println("① 손으로 만든 더블: 스텁(결제 성공) + 페이크(메모리 DB) + 스파이(알림 기록)");
        FakeRepo fake = new FakeRepo(); SpyNotifier spyN = new SpyNotifier();
        System.out.println("   pay → " + new OrderService(new StubGateway(), fake, spyN).pay("A-17", 9_000) + ", 저장 상태 " + fake.status("A-17") + ", 알림 " + spyN.sent);

        System.out.println("\n② 미니 Mockito — 기본 응답, 스텁, verify");
        PaymentGateway pg = mock(PaymentGateway.class);
        System.out.println("   스텁 전: charge=" + pg.charge("A-17", 9_000) + ", refund=" + pg.refund("TX") + ", fee=" + pg.fee(1) + ", history=" + pg.history("A-17"));
        when(pg.charge("A-17", 9_000)).thenReturn("TX-9");
        System.out.println("   when(pg.charge(\"A-17\", 9000)).thenReturn(\"TX-9\") 뒤: A-17/9000 → " + pg.charge("A-17", 9_000) + ", A-17/1 → " + pg.charge("A-17", 1));
        OrderRepo repo = mock(OrderRepo.class); Notifier noti = mock(Notifier.class);
        new OrderService(pg, repo, noti).pay("A-17", 9_000);
        System.out.println("   verify(repo).save(\"A-17\", \"PAID\") → " + attempt(() -> verify(repo).save("A-17", "PAID")));
        System.out.println("   verify(noti).send(\"lee\", any())    → " + attempt(() -> verify(noti).send("lee", any())));

        System.out.println("\n③ 인자 매처 — 매처는 스레드의 스택에 쌓이고 가짜 값을 돌려줌");
        System.out.println("   when(pg.charge(any(), anyLong()))      → " + attempt(() -> when(pg.charge(any(), anyLong())).thenReturn("TX-ANY")) + ", 이제 B-1/5 → " + pg.charge("B-1", 5));
        System.out.println("   when(pg.charge(\"C-1\", anyLong()))     → " + attempt(() -> when(pg.charge("C-1", anyLong())).thenReturn("X")));
        System.out.println("   when(pg.charge(eq(\"C-1\"), anyLong())) → " + attempt(() -> when(pg.charge(eq("C-1"), anyLong())).thenReturn("TX-C")) + ", 이제 C-1/7 → " + pg.charge("C-1", 7));

        System.out.println("\n④ 스파이 — when(spy.x())는 스텁을 거는 순간 진짜 메서드를 한 번 부름");
        List<String> realSent = new ArrayList<>();
        PaymentGateway real = new StubGateway() { @Override public String charge(String o, long amt) { realSent.add("진짜 결제 " + o); return "REAL"; } };
        PaymentGateway spy = spy(PaymentGateway.class, real);
        when(spy.charge("D-1", 100)).thenReturn("FAKE");
        System.out.println("   스텁을 건 뒤 spy.charge → " + spy.charge("D-1", 100) + ", 그동안 진짜로 결제된 기록 " + realSent);

        System.out.println("\n⑤ JDK 프록시로는 클래스를 목으로 만들 수 없음");
        System.out.println("   " + attempt(() -> mock(OrderService.class)));

        System.out.println("\n⑥ 같은 동작, 리팩터링 후 — 구현을 확인한 테스트 vs 상태를 확인한 테스트");
        for (boolean v2 : new boolean[] { false, true }) {
            PaymentGateway g = mock(PaymentGateway.class); when(g.charge(any(), anyLong())).thenReturn("TX-1");
            OrderRepo r = mock(OrderRepo.class); Notifier n = mock(Notifier.class);
            OrderService s = v2 ? new OrderServiceV2(g, r, n) : new OrderService(g, r, n);
            s.pay("A-17", 9_000);
            String mockTest = attempt(() -> verify(n).send("kim", "A-17 결제 완료"));
            FakeRepo fr = new FakeRepo(); SpyNotifier sn = new SpyNotifier();
            String result = (v2 ? new OrderServiceV2(new StubGateway(), fr, sn) : new OrderService(new StubGateway(), fr, sn)).pay("A-17", 9_000);
            String stateTest = "TX-1".equals(result) && "PAID".equals(fr.status("A-17")) && sn.sent.size() == 1 ? "통과" : "실패";
            System.out.printf("   %-4s 목·verify(알림 문구까지) → %s%n        페이크·상태(결과·저장·알림 1건) → %s%n", v2 ? "V2" : "V1", mockTest, stateTest);
        }
    }
}

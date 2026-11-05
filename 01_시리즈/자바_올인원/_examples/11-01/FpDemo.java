import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-01 함수형 프로그래밍이란 — ①~⑥ */
public class FpDemo {
    record Order(String customer, int amount) {}

    static int calls = 0;
    static int taxRate = 10;                                  // ② 바깥 상태

    static int pureTotal(int price, int rate) { return price + price * rate / 100; }   // 순수
    static int impureTotal(int price) { calls++; return price + price * taxRate / 100; } // 바깥을 읽고 바꿈

    static int depth = 0;
    static long sumTo(long n) { depth++; return n == 0 ? 0 : n + sumTo(n - 1); }       // ⑥ 꼬리 재귀처럼 보여도…

    public static void main(String[] args) throws Exception {
        List<Order> orders = List.of(new Order("lee", 12000), new Order("kim", 30000), new Order("park", 8000),
                new Order("kim", 15000), new Order("choi", 50000), new Order("han", 11000));

        // ① 명령형 vs 선언형: 1만 원 이상 주문의 고객 이름, 중복 없이, 가나다순, 앞의 3명
        Set<String> seen = new TreeSet<>();
        for (Order o : orders) if (o.amount() >= 10000) seen.add(o.customer());
        List<String> imperative = new ArrayList<>();
        for (String name : seen) { if (imperative.size() == 3) break; imperative.add(name); }
        List<String> declarative = orders.stream()
                .filter(o -> o.amount() >= 10000)
                .map(Order::customer)
                .distinct()
                .sorted()
                .limit(3)
                .toList();
        System.out.println("① 명령형 " + imperative + " · 선언형 " + declarative);

        // ② 순수 함수 vs 바깥 상태에 기대는 함수
        int a1 = impureTotal(1000);
        taxRate = 20;                                         // 누군가 바깥 상태를 바꾸면
        int a2 = impureTotal(1000);
        System.out.println("② impureTotal(1000) → " + a1 + ", 다시 → " + a2 + " (호출 " + calls + "번 기록됨) / pureTotal(1000, 10) → "
                + pureTotal(1000, 10) + ", 다시 → " + pureTotal(1000, 10));

        // ③ 참조 투명성: 순수 함수 호출은 결과값으로 바꿔도 같아요 → 메모이제이션
        long naive = fib(30);
        int naiveCalls = fibCalls;
        fibCalls = 0;
        long memoized = fibMemo(50, new HashMap<>());
        System.out.println("③ 그냥 재귀 fib(30) = " + naive + " (호출 " + String.format("%,d", naiveCalls) + "번) · 메모이제이션 fib(50) = " + memoized + " (호출 " + fibCalls + "번)");

        // ④ 부수 효과 + 병렬: 바깥 ArrayList에 넣기 vs collect
        int lost = 0, failed = 0;
        for (int t = 0; t < 20; t++) {
            List<Integer> shared = new ArrayList<>();
            try {
                IntStream.range(0, 100_000).parallel().forEach(shared::add);   // 하지 마세요
                if (shared.size() != 100_000) lost++;
            } catch (RuntimeException e) { failed++; }
        }
        List<Integer> collected = IntStream.range(0, 100_000).parallel().boxed().toList();
        System.out.println("④ 병렬 forEach로 바깥 리스트에 add 20번 → 원소 유실 " + lost + "번, 예외 " + failed + "번 / collect(toList) → 크기 " + collected.size());

        // ⑤ 동작을 값으로 넘기기: 익명 클래스 vs 람다
        Predicate<Order> bigAnon = new Predicate<Order>() {
            @Override public boolean test(Order o) { return o.amount() >= 20000; }
        };
        Predicate<Order> bigLambda = o -> o.amount() >= 20000;
        System.out.println("⑤ 익명 클래스 " + count(orders, bigAnon) + "건 · 람다 " + count(orders, bigLambda) + "건 · 조합(큰 주문이면서 kim) "
                + count(orders, bigLambda.and(o -> o.customer().equals("kim"))) + "건");

        // ⑥ 자바는 꼬리 호출을 최적화하지 않아요
        try { sumTo(1_000_000); System.out.println("⑥ 끝까지 성공"); }
        catch (StackOverflowError e) { System.out.println("⑥ sumTo(1,000,000) → StackOverflowError (깊이 약 " + String.format("%,d", depth) + "에서) / 반복문 → " + LongStream.rangeClosed(1, 1_000_000).sum()); }
    }

    static int fibCalls = 0;
    static long fib(int n) { fibCalls++; return n < 2 ? n : fib(n - 1) + fib(n - 2); }
    static long fibMemo(int n, Map<Integer, Long> memo) {
        fibCalls++;
        if (n < 2) return n;
        Long hit = memo.get(n);
        if (hit != null) return hit;
        long v = fibMemo(n - 1, memo) + fibMemo(n - 2, memo);   // 순수하니까 결과를 기억해 둬도 돼요
        memo.put(n, v);
        return v;
    }

    static <T> long count(List<T> list, Predicate<T> p) {
        long c = 0;
        for (T t : list) if (p.test(t)) c++;
        return c;
    }
}

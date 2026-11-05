import java.io.*;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-17 Optional 제대로 쓰기 — ①~⑩ */
public class OptDemo {
    record Address(String city) {}
    record User(String name, Address address) {}          // address는 null일 수 있다고 쳐요

    static final Map<String, User> DB = Map.of(
            "u1", new User("민지", new Address("서울")),
            "u2", new User("준호", new Address(null)),
            "u3", new User("서연", null));

    static Optional<User> findUser(String id) { return Optional.ofNullable(DB.get(id)); }
    static Optional<Address> addressOf(User u) { return Optional.ofNullable(u.address()); }

    static int expensiveCalls = 0;
    static String expensiveDefault() { expensiveCalls++; return "기본값(" + expensiveCalls + ")"; }

    public static void main(String[] args) throws Exception {
        // ① 만들기
        System.out.println("① of(\"a\") " + Optional.of("a") + " · ofNullable(null) " + Optional.ofNullable(null) + " · empty() " + Optional.empty()
                + " · of(null) → " + attempt(() -> Optional.of(null)));

        // ② orElse vs orElseGet: 값이 있어도 orElse의 인자는 계산돼요
        Optional<String> present = Optional.of("값");
        expensiveCalls = 0;
        String a = present.orElse(expensiveDefault());
        int afterOrElse = expensiveCalls;
        String b = present.orElseGet(OptDemo::expensiveDefault);
        System.out.println("② 값이 있을 때: orElse → " + a + " (기본값 계산 " + afterOrElse + "번) · orElseGet → " + b + " (추가 계산 " + (expensiveCalls - afterOrElse) + "번)");

        // ③ map·flatMap 사슬: 중간에 null이 있어도 안전하게
        for (String id : List.of("u1", "u2", "u3", "u9")) {
            String city = findUser(id).flatMap(OptDemo::addressOf).map(Address::city).orElse("(도시 모름)");
            System.out.print("③ " + id + "→" + city + "  ");
        }
        System.out.println();
        System.out.println("   map이 null을 돌려주면 → " + Optional.of("x").map(s -> (String) null)
                + " · map(Optional 반환) → " + findUser("u1").map(OptDemo::addressOf) + " · flatMap → " + findUser("u1").flatMap(OptDemo::addressOf));

        // ④ filter
        System.out.println("④ filter(길이>2): " + Optional.of("java").filter(s -> s.length() > 2) + " · " + Optional.of("go").filter(s -> s.length() > 2));

        // ⑤ or(9)·ifPresentOrElse(9)·stream(9)·isEmpty(11)
        Optional<String> cache = Optional.empty();
        Optional<String> fromDb = cache.or(() -> Optional.of("DB에서 읽음"));
        StringBuilder sb = new StringBuilder();
        Optional.empty().ifPresentOrElse(v -> sb.append("있음:").append(v), () -> sb.append("없음"));
        System.out.println("⑤ or → " + fromDb + " · ifPresentOrElse → " + sb + " · stream으로 값만 모으기 "
                + Stream.of("u1", "u9", "u3").map(OptDemo::findUser).flatMap(Optional::stream).map(User::name).toList()
                + " · isEmpty " + Optional.empty().isEmpty());

        // ⑥ 꺼내기: get vs orElseThrow
        Optional<String> none = Optional.empty();
        System.out.println("⑥ get() → " + attempt(none::get) + " · orElseThrow() → " + attempt(none::orElseThrow)
                + " · orElseThrow(공급자) → " + attempt(() -> none.orElseThrow(() -> new IllegalStateException("사용자 없음: u9"))));

        // ⑦ 필드로 쓰면: 직렬화가 안 돼요
        record Profile(String name, Optional<String> nickname) implements Serializable {}
        System.out.println("⑦ Optional 필드를 가진 레코드 직렬화 → " + attempt(() -> {
            try (var out = new ObjectOutputStream(new ByteArrayOutputStream())) { out.writeObject(new Profile("민지", Optional.of("mj"))); return "성공"; }
            catch (IOException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
        }));

        // ⑧ 할당 비용: 뜨거운 반복문에서 Optional 반환 vs null 반환
        var mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        int[] keys = IntStream.range(0, 10_000_000).toArray();
        for (int round = 0; round < 3; round++) {
            long m0 = mx.getThreadAllocatedBytes(tid), t0 = System.nanoTime();
            long s1 = 0; for (int k : keys) s1 += lookupOptional(k).orElse(0);
            long m1 = mx.getThreadAllocatedBytes(tid), t1 = System.nanoTime();
            long s2 = 0; for (int k : keys) { Integer v = lookupNullable(k); s2 += v == null ? 0 : v; }
            long m2 = mx.getThreadAllocatedBytes(tid), t2 = System.nanoTime();
            if (round == 0 || round == 2)
                System.out.printf("⑧ %s: Optional 반환 %.1f ms·%,d MB · null 반환 %.1f ms·%,d MB (합 같음 %b)%n", round == 0 ? "첫 번째" : "세 번째",
                        (t1 - t0) / 1e6, (m1 - m0) >> 20, (t2 - t1) / 1e6, (m2 - m1) >> 20, s1 == s2);
        }

        // ⑨ 같음과 정체
        System.out.println("⑨ of(\"a\").equals(of(\"a\")) " + Optional.of("a").equals(Optional.of("a"))
                + " · empty() == empty() " + (Optional.empty() == Optional.empty())
                + " · of(\"a\") == of(\"a\") " + (Optional.of("a") == Optional.of("a")));

        // ⑩ 기본형 Optional: map이 없어요
        OptionalInt max = IntStream.of(3, 9, 4).max();
        System.out.println("⑩ OptionalInt " + max + " · 두 배(boxed 거쳐서) " + max.stream().boxed().findFirst().map(x -> x * 2)
                + " · 바로 꺼내기 " + max.orElse(-1));
    }

    static Optional<Integer> lookupOptional(int k) { return (k & 7) == 0 ? Optional.empty() : Optional.of(k & 127); }
    static Integer lookupNullable(int k) { return (k & 7) == 0 ? null : (k & 127); }

    static String attempt(Supplier<?> s) {
        try { return String.valueOf(s.get()); }
        catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
    }
}

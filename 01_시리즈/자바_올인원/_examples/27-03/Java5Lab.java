import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 27-03 Java 5 — 2004년에 들어온 문법과 라이브러리를 JDK 25에서 실행해 봐요.
 * ① 제네릭(지우개 방식) ② 오토박싱 ③ enum·가변 인자 ④ java.util.concurrent ⑤ 새 메모리 모델(volatile)
 */
public class Java5Lab {

    interface Shape<T extends Number> { T area(); }
    static final class Square implements Shape<Integer> {
        public Integer area() { return 4; }                       // 컴파일러가 Number area() 브리지 메서드를 만들어요
    }

    enum Size { S, M, L, XL }

    public static void main(String[] args) throws Exception {
        generics();
        boxing();
        enumsAndVarargs();
        concurrent();
        memoryModel();
    }

    // ---------- ① 제네릭 ----------

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void generics() {
        System.out.println("① 제네릭(JSR 14) — 타입 인자는 컴파일할 때만, 실행 중엔 지워져요");
        List<String> strings = new ArrayList<>();
        List<Integer> numbers = new ArrayList<>();
        System.out.println("  List<String>.getClass() == List<Integer>.getClass() → " + (strings.getClass() == numbers.getClass()));
        List raw = strings;
        raw.add(42);                                              // 경고만, 실행 중엔 막지 않음(힙 오염)
        String where;
        try {
            String s = strings.get(0);
            where = "꺼냄 " + s;
        } catch (ClassCastException e) {
            where = "넣을 땐 통과, 꺼낼 때 ClassCastException";
        }
        System.out.println("  원시 타입으로 Integer를 넣으면 → " + where);
        List<String> bridges = new ArrayList<>();
        for (Method m : Square.class.getDeclaredMethods()) bridges.add(m.getReturnType().getSimpleName() + " " + m.getName() + (m.isBridge() ? "(브리지)" : ""));
        Collections.sort(bridges);
        System.out.println("  Square의 메서드 " + bridges + " — 지운 뒤에도 재정의가 맞도록 컴파일러가 추가");
        System.out.println();
    }

    // ---------- ② 오토박싱 ----------

    static void boxing() {
        System.out.println("② 오토박싱 — int ↔ Integer 자동 변환");
        Integer a = 127, b = 127, c = 128, d = 128;
        System.out.println("  Integer 127 == 127 → " + (a == b) + " | 128 == 128 → " + (c == d) + " | 128.equals(128) → " + c.equals(d) + " (캐시 -128~127)");
        Map<String, Integer> stock = new HashMap<>();
        String npe;
        try {
            int n = stock.get("없는 상품");                        // null을 int로 풀다가
            npe = "값 " + n;
        } catch (NullPointerException e) {
            npe = "NullPointerException";
        }
        System.out.println("  int n = map.get(\"없는 상품\") → " + npe);
        long best1 = Long.MAX_VALUE, best2 = Long.MAX_VALUE;
        for (int r = 0; r < 5; r++) {
            long t0 = System.nanoTime();
            Long boxed = 0L;
            for (int i = 0; i < 20_000_000; i++) boxed += i;      // 매번 Long 객체
            best1 = Math.min(best1, System.nanoTime() - t0);
            t0 = System.nanoTime();
            long prim = 0;
            for (int i = 0; i < 20_000_000; i++) prim += i;
            best2 = Math.min(best2, System.nanoTime() - t0);
            if (boxed + prim == 1) System.out.println();
        }
        System.out.printf("  2천만 번 더하기(5번 중 최소): Long %.1f ms vs long %.1f ms%n", best1 / 1e6, best2 / 1e6);
        System.out.println();
    }

    // ---------- ③ enum·가변 인자·향상된 for ----------

    static int sum(int... xs) {
        int s = 0;
        for (int x : xs) s += x;                                  // 향상된 for
        return s;
    }

    static void enumsAndVarargs() {
        System.out.println("③ enum(JSR 201)·가변 인자·향상된 for·정적 import");
        EnumSet<Size> big = EnumSet.range(Size.L, Size.XL);
        System.out.println("  Size.valueOf(\"M\").ordinal() = " + Size.valueOf("M").ordinal() + " | EnumSet.range(L, XL) = " + big
                + " (" + big.getClass().getSimpleName() + ", 비트 하나로 원소 표시)");
        System.out.println("  sum() = " + sum() + ", sum(1, 2, 3) = " + sum(1, 2, 3) + ", sum(new int[]{4, 5}) = " + sum(new int[] {4, 5}));
        System.out.println("  Arrays.asList(new int[]{1, 2, 3}).size() = " + Arrays.asList(new int[] {1, 2, 3}).size()
                + " (int[] 하나를 원소 하나로) vs Arrays.asList(1, 2, 3).size() = " + Arrays.asList(1, 2, 3).size());
        System.out.println("  printf(5.0): " + String.format("%s %05.1f %,d", "합계", 3.14159, 1234567));
        System.out.println();
    }

    // ---------- ④ java.util.concurrent(JSR 166) ----------

    static void concurrent() throws Exception {
        System.out.println("④ java.util.concurrent(JSR 166, 더그 리) — 스레드 2개가 맵에 50만 번씩 더하기");
        for (String kind : List.of("Collections.synchronizedMap(HashMap)", "ConcurrentHashMap.merge")) {
            long best = Long.MAX_VALUE;
            long total = 0;
            for (int r = 0; r < 5; r++) {
                Map<Integer, Long> map = kind.startsWith("Coll") ? Collections.synchronizedMap(new HashMap<>()) : new ConcurrentHashMap<>();
                ExecutorService ex = Executors.newFixedThreadPool(2);
                long t0 = System.nanoTime();
                for (int t = 0; t < 2; t++) {
                    ex.submit(() -> {
                        for (int i = 0; i < 500_000; i++) {
                            int key = i % 1000;
                            if (map instanceof ConcurrentHashMap<Integer, Long> chm) chm.merge(key, 1L, Long::sum);
                            else synchronized (map) { map.merge(key, 1L, Long::sum); }
                        }
                    });
                }
                ex.shutdown();
                ex.awaitTermination(1, TimeUnit.MINUTES);
                best = Math.min(best, System.nanoTime() - t0);
                total = map.values().stream().mapToLong(Long::longValue).sum();
            }
            System.out.printf("  %-38s %5.1f ms | 합계 %,d%n", kind, best / 1e6, total);
        }
        AtomicLong counter = new AtomicLong();
        long[] plain = {0};
        ExecutorService ex = Executors.newFixedThreadPool(2);
        for (int t = 0; t < 2; t++) ex.submit(() -> { for (int i = 0; i < 1_000_000; i++) { counter.incrementAndGet(); plain[0]++; } });
        ex.shutdown();
        ex.awaitTermination(1, TimeUnit.MINUTES);
        System.out.println("  AtomicLong 200만 → " + counter.get() + " | 그냥 long++ → " + (plain[0] == 2_000_000 ? "200만(이번엔 운 좋게)" : "200만보다 작음(증가가 사라짐)"));
        System.out.println();
    }

    // ---------- ⑤ 새 메모리 모델(JSR 133): volatile ----------

    static boolean plainFlag;
    static volatile boolean volatileFlag;

    static void memoryModel() throws Exception {
        System.out.println("⑤ 새 메모리 모델(JSR 133) — 다른 스레드가 바꾼 깃발을 보나(1초 기다림)");
        Thread t1 = new Thread(() -> { long n = 0; while (!plainFlag) n++; });
        Thread t2 = new Thread(() -> { long n = 0; while (!volatileFlag) n++; });
        t1.setDaemon(true);
        t2.setDaemon(true);
        t1.start();
        t2.start();
        Thread.sleep(300);                                       // JIT이 반복문을 컴파일할 시간
        plainFlag = true;
        volatileFlag = true;
        t1.join(1000);
        t2.join(1000);
        System.out.println("  그냥 boolean 깃발 → 멈췄나? " + !t1.isAlive() + " | volatile 깃발 → 멈췄나? " + !t2.isAlive());
    }
}

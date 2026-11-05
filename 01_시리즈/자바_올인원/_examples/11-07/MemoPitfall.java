import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.*;

/** 11-07 ⑨ — 재귀 함수를 computeIfAbsent로 메모이제이션하면? */
public class MemoPitfall {
    static final Map<Integer, Long> chm = new ConcurrentHashMap<>();
    static final Map<Integer, Long> hm = new HashMap<>();

    static long fibChm(int n) { return n < 2 ? n : chm.computeIfAbsent(n, k -> fibChm(k - 1) + fibChm(k - 2)); }
    static long fibHm(int n)  { return n < 2 ? n : hm.computeIfAbsent(n, k -> fibHm(k - 1) + fibHm(k - 2)); }
    static final Map<Integer, Long> safe = new HashMap<>();
    static long fibSafe(int n) {                       // 계산을 먼저 끝내고 넣기
        if (n < 2) return n;
        Long hit = safe.get(n);
        if (hit != null) return hit;
        long r = fibSafe(n - 1) + fibSafe(n - 2);
        safe.put(n, r);
        return r;
    }

    public static void main(String[] args) {
        System.out.println("⑨ ConcurrentHashMap.computeIfAbsent 재귀 → " + attempt(() -> fibChm(30)));
        System.out.println("   HashMap.computeIfAbsent 재귀        → " + attempt(() -> fibHm(30)));
        System.out.println("   get → 계산 → put                     → " + attempt(() -> fibSafe(90)));
    }

    static String attempt(Supplier<Object> s) {
        try { return String.valueOf(s.get()); }
        catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
    }
}

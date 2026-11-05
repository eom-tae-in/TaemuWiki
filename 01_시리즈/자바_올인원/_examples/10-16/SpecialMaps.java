import java.lang.ref.Reference;
import java.lang.reflect.Field;
import java.util.*;

/** 10-16 특수 목적 Map — ①~⑧. 실행: java --add-opens java.base/java.util=ALL-UNNAMED -cp out SpecialMaps */
public class SpecialMaps {
    enum Day { MON, TUE, WED, THU, FRI, SAT, SUN }

    static final class Session {                    // equals를 재정의하지 않은 키
        final String id; Session(String id) { this.id = id; }
        @Override public String toString() { return id; }
    }

    record Holder(Session owner, String data) {}     // 값이 키를 붙잡는 경우

    static long sink;

    public static void main(String[] args) throws Exception {
        // ① EnumMap: 선언 순서, 속은 배열
        EnumMap<Day, String> plan = new EnumMap<>(Day.class);
        plan.put(Day.FRI, "회고"); plan.put(Day.MON, "기획"); plan.put(Day.WED, null);
        Object[] vals = (Object[]) get(plan, EnumMap.class, "vals");
        System.out.println("① EnumMap → " + plan + " / 속 배열 길이 " + vals.length + " / put(null 키) → "
                + attempt(() -> plan.put(null, "x")));

        // ② 열거형 키로 get 1억 번: EnumMap vs HashMap
        Map<Day, Integer> hm = new HashMap<>(), em = new EnumMap<>(Day.class);
        for (Day d : Day.values()) { hm.put(d, d.ordinal()); em.put(d, d.ordinal()); }
        Day[] keys = Day.values();
        for (int round = 0; round < 5; round++) {
            long a = loop(hm, keys), b = loop(em, keys);
            if (round == 4) System.out.printf("② get 1억 번: HashMap %d ms · EnumMap %d ms%n", a, b);
        }

        // ③ IdentityHashMap: equals가 아니라 ==
        String k1 = new String("ab"), k2 = new String("ab");
        Map<String, Integer> h = new HashMap<>(), id = new IdentityHashMap<>();
        h.put(k1, 1); h.put(k2, 2); id.put(k1, 1); id.put(k2, 2);
        System.out.println("③ 같은 내용의 String 두 개: HashMap 크기 " + h.size() + " · IdentityHashMap 크기 " + id.size()
                + " / id.get(\"ab\" 리터럴) = " + id.get("ab"));

        // ④ 박싱 캐시와 ==: 127은 같은 객체, 128은 다른 객체
        Map<Integer, String> boxes = new IdentityHashMap<>();
        boxes.put(127, "a"); boxes.put(127, "b"); boxes.put(128, "c"); boxes.put(128, "d");
        System.out.println("④ IdentityHashMap에 127 두 번, 128 두 번 → 크기 " + boxes.size());

        // ⑤ IdentityHashMap의 속: 키와 값을 한 배열에 번갈아
        Map<String, String> small = new IdentityHashMap<>();
        small.put("k", "v");
        Object[] table = (Object[]) get(small, IdentityHashMap.class, "table");
        int at = -1;
        for (int i = 0; i < table.length; i++) if (table[i] == "k") at = i;
        System.out.println("⑤ IdentityHashMap 기본 table 길이 " + table.length + " / 키 \"k\"는 " + at + "번 칸, 값은 바로 옆 " + (at + 1) + "번 칸 = " + table[at + 1]);

        // ⑥ WeakHashMap: 키를 아무도 안 쓰면 항목이 사라져요
        WeakHashMap<Session, String> cache = new WeakHashMap<>();
        Session s1 = new Session("s1"), s2 = new Session("s2"), s3 = new Session("s3");
        cache.put(s1, "데이터1"); cache.put(s2, "데이터2"); cache.put(s3, "데이터3");
        int before = cache.size();
        s2 = null; s3 = null;                                   // s1만 계속 씀
        int after = waitForGc(cache, 1);
        System.out.println("⑥ WeakHashMap 크기 " + before + " → 강한 참조 2개를 버리고 GC 후 " + after + " " + cache.keySet());
        Reference.reachabilityFence(s1);                         // 여기까지는 s1을 쓰고 있다고 JVM에 알려 줘요

        // ⑦ 값이 키를 붙잡으면 영영 안 사라져요
        WeakHashMap<Session, Holder> leak = new WeakHashMap<>();
        Session owner = new Session("o1");
        leak.put(owner, new Holder(owner, "값 안에 키 참조"));
        owner = null;
        System.out.println("⑦ 값이 키를 참조 → GC 후에도 크기 " + waitForGc(leak, 0));

        // ⑧ 리터럴 문자열·작은 Integer 키는 언제나 살아 있어요
        WeakHashMap<Object, String> lit = new WeakHashMap<>();
        lit.put("literal", "x"); lit.put(100, "y"); lit.put(new String("fresh"), "z");
        System.out.println("⑧ 리터럴·캐시된 Integer·new String 키 → GC 후 " + waitForGc(lit, 2) + "개 남음 " + lit.keySet());
    }

    static long loop(Map<Day, Integer> m, Day[] keys) {
        long t = System.nanoTime();
        for (int r = 0; r < 100_000_000 / 7; r++) for (Day d : keys) sink += m.get(d);
        return (System.nanoTime() - t) / 1_000_000;
    }

    /** GC를 몇 번 요청하며 크기가 target이 될 때까지 기다려요(최대 약 2초). */
    static int waitForGc(Map<?, ?> m, int target) throws InterruptedException {
        for (int i = 0; i < 20 && m.size() != target; i++) { System.gc(); Thread.sleep(100); }
        return m.size();
    }

    static Object get(Object o, Class<?> c, String name) throws Exception {
        Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(o);
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}

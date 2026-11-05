import java.lang.reflect.Field;
import java.util.*;

/** 10-20 레거시 컬렉션 — ①~⑦. 실행: java --add-opens java.base/java.util=ALL-UNNAMED -cp out LegacyDemo */
public class LegacyDemo {
    public static void main(String[] args) throws Exception {
        // ① Vector는 2배씩, ArrayList는 1.5배씩
        Vector<Integer> v = new Vector<>();
        StringBuilder vg = new StringBuilder();
        int last = -1;
        for (int i = 0; i < 100; i++) { v.add(i); if (v.capacity() != last) { vg.append(v.capacity()).append(' '); last = v.capacity(); } }
        System.out.println("① Vector 용량 변화 → " + vg.toString().trim() + " (ArrayList는 10 15 22 33 49 73 109)");

        // ② Hashtable은 null 키·값을 거부
        Hashtable<String, String> ht = new Hashtable<>();
        System.out.println("② Hashtable.put(null, x) → " + attempt(() -> ht.put(null, "x")) + " / put(k, null) → " + attempt(() -> ht.put("k", null))
                + " / HashMap은 둘 다 OK → " + attempt(() -> { Map<String, String> m = new HashMap<>(); m.put(null, "x"); m.put("k", null); return m; }));

        // ③ Hashtable의 칸 수: 11에서 시작해 2n+1로, 칸 번호는 나머지 연산
        Hashtable<Integer, Integer> grow = new Hashtable<>();
        StringBuilder hg = new StringBuilder(len(grow) + " ");
        int prev = len(grow);
        for (int i = 0; i < 100; i++) { grow.put(i, i); if (len(grow) != prev) { prev = len(grow); hg.append(prev).append(' '); } }
        System.out.println("③ Hashtable 칸 수 → " + hg.toString().trim() + " / HashMap은 16 32 64 128 256");

        // ④ Enumeration은 fail-fast가 아니에요
        Vector<String> names = new Vector<>(List.of("a", "b", "c", "d"));
        StringBuilder seen = new StringBuilder();
        for (Enumeration<String> e = names.elements(); e.hasMoreElements(); ) {
            String s = e.nextElement();
            seen.append(s);
            if (s.equals("b")) names.remove(s);          // 반복 중 지우기
        }
        Vector<String> names2 = new Vector<>(List.of("a", "b", "c", "d"));
        String it = attempt(() -> { for (String s : names2) if (s.equals("b")) names2.remove(s); return "예외 없음"; });
        System.out.println("④ Enumeration 중 b 삭제 → 본 원소 " + seen + " (c를 건너뜀), 남은 " + names + " / for-each(Iterator) → " + it);

        // ⑤ Properties는 Hashtable<Object,Object>를 상속 — String 아닌 값은 getProperty에서 안 보여요
        Properties p = new Properties();
        p.setProperty("timeout", "30");
        p.put("retries", 3);                              // Hashtable 메서드라 컴파일은 돼요
        System.out.println("⑤ getProperty(timeout)=" + p.getProperty("timeout") + " getProperty(retries)=" + p.getProperty("retries")
                + " / get(retries)=" + p.get("retries") + " / stringPropertyNames=" + new TreeSet<>(p.stringPropertyNames()));

        // ⑥ 다리 놓기: Enumeration ↔ Iterator·List
        Enumeration<String> en = Collections.enumeration(List.of("x", "y", "z"));
        List<String> asList = Collections.list(Collections.enumeration(List.of("x", "y", "z")));
        StringBuilder viaIt = new StringBuilder();
        en.asIterator().forEachRemaining(viaIt::append);
        StringTokenizer tok = new StringTokenizer("가 나 다");
        System.out.println("⑥ Collections.list → " + asList + " (" + asList.getClass().getSimpleName() + ") / asIterator → " + viaIt
                + " / StringTokenizer도 Enumeration? " + (tok instanceof Enumeration) + " 토큰 " + tok.countTokens() + "개");

        // ⑦ 메서드마다 잠가도 '확인 후 넣기'는 경쟁해요
        Vector<Integer> shared = new Vector<>();
        Runnable job = () -> { for (int i = 0; i < 20_000; i++) if (!shared.contains(i)) shared.add(i); };
        Thread t1 = new Thread(job), t2 = new Thread(job);
        t1.start(); t2.start(); t1.join(); t2.join();
        System.out.println("⑦ 두 스레드가 0~19,999를 '없으면 추가' → Vector 크기 " + shared.size() + " (20,000이어야 하는데 중복 " + (shared.size() - 20_000) + "개)");
    }

    static int len(Hashtable<?, ?> h) throws Exception {
        Field f = Hashtable.class.getDeclaredField("table"); f.setAccessible(true);
        return ((Object[]) f.get(h)).length;
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}

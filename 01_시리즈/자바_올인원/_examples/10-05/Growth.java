import java.lang.reflect.Field;
import java.util.*;

/** ArrayList의 내부 배열(elementData)을 리플렉션으로 들여다보기 — 실행: java --add-opens java.base/java.util=ALL-UNNAMED */
public class Growth {
    static final Field DATA;
    static { try { DATA = ArrayList.class.getDeclaredField("elementData"); DATA.setAccessible(true); } catch (Exception e) { throw new RuntimeException(e); } }
    static Object[] data(ArrayList<?> l) { try { return (Object[]) DATA.get(l); } catch (Exception e) { throw new RuntimeException(e); } }
    static int cap(ArrayList<?> l) { return data(l).length; }

    /** add를 n번 하면서 용량이 바뀌는 순간만 기록 */
    static String growth(ArrayList<Integer> l, int n) {
        StringBuilder sb = new StringBuilder().append(cap(l));
        for (int i = 0; i < n; i++) { int before = cap(l); l.add(i); if (cap(l) != before) sb.append(" → ").append(cap(l)); }
        return sb.toString();
    }

    public static void main(String[] args) {
        System.out.println("① new ArrayList<>()  : " + growth(new ArrayList<>(), 200));
        System.out.println("② new ArrayList<>(0) : " + growth(new ArrayList<>(0), 30));
        System.out.println("③ new ArrayList<>(100): " + growth(new ArrayList<>(100), 200));

        // ④ 100만 개를 넣는 동안: 늘린 횟수와 복사한 원소 수
        ArrayList<Integer> big = new ArrayList<>();
        int grows = 0; long copied = 0;
        for (int i = 0; i < 1_000_000; i++) {
            int before = cap(big);
            big.add(i);
            if (cap(big) != before) { grows++; copied += big.size() - 1; }
        }
        System.out.printf("④ 100만 개 add: 용량 늘리기 %d번, 복사한 원소 합계 %,d개(원소당 %.2f번), 마지막 용량 %,d%n",
                grows, copied, copied / 1_000_000.0, cap(big));

        // ⑤ 지우면 마지막 칸을 null로 — GC가 객체를 가져갈 수 있게
        ArrayList<String> s = new ArrayList<>(List.of("가", "나", "다"));
        s.remove(0);
        Object[] d = data(s);
        System.out.println("⑤ remove(0) 후 elementData = " + Arrays.toString(d) + ", size = " + s.size());

        // ⑥ clear는 칸을 비우지만 배열은 그대로, trimToSize는 배열을 줄인다
        ArrayList<Integer> t = new ArrayList<>(); for (int i = 0; i < 1000; i++) t.add(i);
        t.clear();
        int afterClear = cap(t);
        t.trimToSize();
        System.out.println("⑥ 1000개 후 clear() → 용량 " + afterClear + ", trimToSize() → 용량 " + cap(t));
    }
}

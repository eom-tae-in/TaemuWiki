import java.util.*;

/** ArrayList vs LinkedList — 교과서가 LinkedList 편을 드는 경우까지 재 보기 (대략적인 측정, 실행마다 다름) */
public class Versus {
    static long sink;
    static Object[] junk = new Object[1 << 20];
    static double ms(Runnable r) {
        for (int i = 0; i < 3; i++) r.run();
        double[] t = new double[5];
        for (int i = 0; i < t.length; i++) { long s = System.nanoTime(); r.run(); t[i] = (System.nanoTime() - s) / 1e6; }
        Arrays.sort(t); return t[t.length / 2];
    }
    public static void main(String[] args) {
        int n = 1_000_000;
        Integer[] boxed = new Integer[n]; for (int i = 0; i < n; i++) boxed[i] = i;

        // ① 한 바퀴 돌기: 둘 다 O(n)
        List<Integer> al = new ArrayList<>(Arrays.asList(boxed));
        List<Integer> llSeq = new LinkedList<>(Arrays.asList(boxed));                    // 노드를 연달아 할당
        List<Integer> llScattered = new LinkedList<>();                                   // 노드 사이사이에 다른 객체를 끼워 할당
        for (int i = 0; i < n; i++) { llScattered.add(boxed[i]); junk[i & (junk.length - 1)] = new byte[48]; }
        System.gc();
        System.out.printf("① 100만 개 for-each 합계: ArrayList %.1f ms · LinkedList(연달아 할당) %.1f ms · LinkedList(흩어 할당) %.1f ms%n",
                ms(() -> { long s = 0; for (int x : al) s += x; sink += s; }),
                ms(() -> { long s = 0; for (int x : llSeq) s += x; sink += s; }),
                ms(() -> { long s = 0; for (int x : llScattered) s += x; sink += s; }));

        // ② 가운데에 인덱스로 넣기 2만 번: 둘 다 O(n) — ArrayList는 밀기, LinkedList는 걸어가기
        int m = 20_000;
        System.out.printf("② add(size/2, x) %,d번(최종 %,d개): ArrayList %.1f ms · LinkedList %.1f ms%n", m, m,
                ms(() -> { List<Integer> l = new ArrayList<>(); for (int i = 0; i < m; i++) l.add(l.size() / 2, i); sink += l.size(); }),
                ms(() -> { List<Integer> l = new LinkedList<>(); for (int i = 0; i < m; i++) l.add(l.size() / 2, i); sink += l.size(); }));

        // ③ LinkedList에 가장 유리한 경우: 반복자로 위치를 들고 그 자리에 계속 끼워 넣기
        int base = 100_000, ins = 100_000;
        System.out.printf("③ 원소 %,d개의 가운데에 %,d개 끼우기: ArrayList.add(i) %.1f ms · LinkedList ListIterator.add %.1f ms%n", base, ins,
                ms(() -> { List<Integer> l = new ArrayList<>(Arrays.asList(boxed).subList(0, base)); int pos = base / 2;
                           for (int i = 0; i < ins; i++) l.add(pos++, i); sink += l.size(); }),
                ms(() -> { List<Integer> l = new LinkedList<>(Arrays.asList(boxed).subList(0, base));
                           ListIterator<Integer> it = l.listIterator(base / 2);
                           for (int i = 0; i < ins; i++) it.add(i); sink += l.size(); }));

        // ④ 반복하면서 절반 지우기
        System.out.printf("④ 20만 개 중 짝수 지우기: ArrayList iterator.remove %.1f ms · LinkedList iterator.remove %.1f ms · ArrayList.removeIf %.1f ms%n",
                ms(() -> { List<Integer> l = new ArrayList<>(Arrays.asList(boxed).subList(0, 200_000)); for (Iterator<Integer> it = l.iterator(); it.hasNext(); ) if (it.next() % 2 == 0) it.remove(); sink += l.size(); }),
                ms(() -> { List<Integer> l = new LinkedList<>(Arrays.asList(boxed).subList(0, 200_000)); for (Iterator<Integer> it = l.iterator(); it.hasNext(); ) if (it.next() % 2 == 0) it.remove(); sink += l.size(); }),
                ms(() -> { List<Integer> l = new ArrayList<>(Arrays.asList(boxed).subList(0, 200_000)); l.removeIf(x -> x % 2 == 0); sink += l.size(); }));
        // ⑤ 큐로 쓰기: 넣고 빼기 100만 번
        System.out.printf("⑤ 큐 offer+poll 100만 번: ArrayDeque %.1f ms · LinkedList %.1f ms%n",
                ms(() -> { Deque<Integer> q = new ArrayDeque<>(); for (int i = 0; i < n; i++) { q.offer(boxed[i]); if (i % 2 == 1) sink += q.poll(); } sink += q.size(); }),
                ms(() -> { Deque<Integer> q = new LinkedList<>(); for (int i = 0; i < n; i++) { q.offer(boxed[i]); if (i % 2 == 1) sink += q.poll(); } sink += q.size(); }));
        System.out.println("(sink=" + sink % 10 + ")");
    }
}

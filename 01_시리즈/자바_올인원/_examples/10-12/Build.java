import java.util.*;

/** 정렬된 맵으로 TreeMap 만들기: 하나씩 put(O(n log n)) vs 생성자(buildFromSorted, O(n)) — 실행: --add-opens java.base/java.util=ALL-UNNAMED */
public class Build {
    public static void main(String[] args) throws Exception {
        int n = 1_000_000;
        TreeMap<Integer, Integer> src = new TreeMap<>();
        for (int i = 0; i < n; i++) src.put(i, i);
        double put = Double.MAX_VALUE, ctor = Double.MAX_VALUE; TreeMap<Integer, Integer> last = null;
        for (int r = 0; r < 5; r++) {
            long s = System.nanoTime();
            TreeMap<Integer, Integer> a = new TreeMap<>(); for (var e : src.entrySet()) a.put(e.getKey(), e.getValue());
            put = Math.min(put, (System.nanoTime() - s) / 1e6);
            s = System.nanoTime();
            last = new TreeMap<>(src);                                       // SortedMap을 받는 생성자
            ctor = Math.min(ctor, (System.nanoTime() - s) / 1e6);
        }
        System.out.printf("100만 개: 하나씩 put %.0f ms · new TreeMap<>(sortedMap) %.0f ms, 만들어진 트리 높이 %d (하나씩 넣으면 %d)%n",
                put, ctor, TreeDump.height(TreeDump.ROOT.get(last)), TreeDump.height(TreeDump.ROOT.get(src)));
    }
}

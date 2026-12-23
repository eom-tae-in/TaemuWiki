import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import org.openjdk.jol.info.ClassLayout;
import org.openjdk.jol.info.GraphLayout;

/** 99-05: JOL로 객체 크기를 정확히 재고, 기본형 전용 컬렉션(fastutil)과 견줘요. 실행: mvn -q compile exec:exec */
public class JolLab {
    static final int N = 1_000_000;

    static void size(String name, Object o) {
        long b = GraphLayout.parseInstance(o).totalSize();
        System.out.printf("  %-32s %,12d B  원소당 %5.1f B%n", name, b, b / (double) N);
    }

    public static void main(String[] args) throws Exception {
        System.out.println("객체 하나의 크기");
        var map = new HashMap<Integer, Integer>();
        map.put(1, 1);
        System.out.println("  Integer " + ClassLayout.parseClass(Integer.class).instanceSize() + " B, HashMap.Node "
                + ClassLayout.parseClass(Class.forName("java.util.HashMap$Node")).instanceSize() + " B, LinkedList.Node "
                + ClassLayout.parseClass(Class.forName("java.util.LinkedList$Node")).instanceSize() + " B");
        System.out.println(ClassLayout.parseClass(Class.forName("java.util.HashMap$Node")).toPrintable());

        var ints = new int[N];
        var list = new ArrayList<Integer>(N);
        var linked = new LinkedList<Integer>();
        var hm = new HashMap<Integer, Integer>();
        var hs = new HashSet<Integer>();
        var bits = new BitSet(N * 7);
        var fl = new IntArrayList(N);
        var fs = new IntOpenHashSet(N);
        var fm = new Int2IntOpenHashMap(N);
        for (int i = 0; i < N; i++) {
            int k = i * 7;                       // ComplexityLab과 같은 키
            ints[i] = k; list.add(k); linked.add(k); hm.put(k, k); hs.add(k); bits.set(k); fl.add(k); fs.add(k); fm.put(k, k);
        }
        System.out.println("정수 " + N + "개를 담은 구조 전체 (JOL이 참조를 따라가며 더한 값)");
        size("int[]", ints);
        size("fastutil IntArrayList", fl);
        size("ArrayList<Integer>", list);
        size("LinkedList<Integer>", linked);
        size("BitSet", bits);
        size("fastutil IntOpenHashSet", fs);
        size("HashSet<Integer>", hs);
        size("fastutil Int2IntOpenHashMap", fm);
        size("HashMap<Integer, Integer>", hm);
    }
}

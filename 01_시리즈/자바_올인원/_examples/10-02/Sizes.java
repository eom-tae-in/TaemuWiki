import java.lang.reflect.Field;
import java.util.*;

/** 원소 하나를 담는 데 드는 '그릇 쪽' 메모리: 노드·엔트리·배열 칸의 크기 (Instrumentation.getObjectSize = 얕은 크기) */
public class Sizes {
    static long size(Object o) { return SizeAgent.sizeOf(o); }
    static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(target);
    }
    public static void main(String[] args) throws Exception {
        System.out.println("① new Object() = " + size(new Object()) + "B, Integer = " + size(1000) + "B, String \"가\" = " + size("가") + "B(내부 byte[] 제외)");

        ArrayList<Integer> al = new ArrayList<>(); for (int i = 0; i < 1000; i++) al.add(i);
        Object[] data = (Object[]) field(al, "elementData");
        System.out.println("② ArrayList 1000개: 내부 배열 길이 " + data.length + ", 배열 크기 " + size(data) + "B → 원소당 약 " + String.format("%.1f", size(data) / 1000.0) + "B");

        LinkedList<Integer> ll = new LinkedList<>(List.of(1, 2));
        System.out.println("③ LinkedList 노드(Node: item·next·prev) = " + size(field(ll, "first")) + "B");

        HashMap<Integer, Integer> hm = new HashMap<>(); for (int i = 0; i < 1000; i++) hm.put(i, i);
        Object[] table = (Object[]) field(hm, "table");
        Object node = hm.entrySet().iterator().next();
        System.out.println("④ HashMap 1000개: 노드(Node: hash·key·value·next) = " + size(node) + "B, 버킷 배열 길이 " + table.length
                + "(" + size(table) + "B) → 원소당 약 " + String.format("%.1f", size(node) + size(table) / 1000.0) + "B");

        TreeMap<Integer, Integer> tm = new TreeMap<>(Map.of(1, 1));
        System.out.println("⑤ TreeMap 엔트리(Entry: key·value·left·right·parent·color) = " + size(tm.entrySet().iterator().next()) + "B");

        ArrayDeque<Integer> dq = new ArrayDeque<>(); for (int i = 0; i < 1000; i++) dq.add(i);
        System.out.println("⑥ ArrayDeque 1000개: 내부 배열 길이 " + ((Object[]) field(dq, "elements")).length + " → 원소당 약 "
                + String.format("%.1f", size(field(dq, "elements")) / 1000.0) + "B");
        System.out.println("※ 위 숫자는 '그릇' 비용이고, 원소 객체(여기선 Integer 16B)는 따로예요");
    }
}

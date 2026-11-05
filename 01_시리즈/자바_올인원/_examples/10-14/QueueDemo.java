import java.lang.reflect.Field;
import java.util.*;

/** 10-14 Queue·Deque — ①~⑧. 실행: java --add-opens java.base/java.util=ALL-UNNAMED -cp out QueueDemo */
public class QueueDemo {
    public static void main(String[] args) throws Exception {
        // ① 빈 큐에서: 예외를 던지는 쪽 vs 특별한 값을 돌려주는 쪽
        Queue<String> empty = new ArrayDeque<>();
        System.out.println("① poll=" + empty.poll() + " peek=" + empty.peek()
                + " / remove → " + attempt(empty::remove) + " / element → " + attempt(empty::element));

        // ② 큐: 먼저 온 손님이 먼저
        Queue<String> line = new ArrayDeque<>();
        line.offer("손님1"); line.offer("손님2"); line.offer("손님3");
        System.out.println("② " + line + " → peek=" + line.peek() + ", poll=" + line.poll() + ", poll=" + line.poll() + " → 남은 " + line);

        // ③ 스택: Deque의 push/pop은 '앞쪽' 끝을 써요
        Deque<Integer> stack = new ArrayDeque<>();
        stack.push(1); stack.push(2); stack.push(3);
        String shown = stack.toString();
        System.out.println("③ push 1,2,3 → " + shown + " / pop=" + stack.pop() + " peek=" + stack.peek() + " → " + stack);

        // ④ Stack 클래스: Vector라서 스택답지 않은 일도 돼요
        Stack<Integer> old = new Stack<>();
        old.push(1); old.push(2); old.push(3);
        StringBuilder order = new StringBuilder();
        for (int v : old) order.append(v).append(' ');
        String before = old.toString();
        old.add(0, 99);
        System.out.println("④ Stack push 1,2,3 → " + before + " (for-each: " + order.toString().trim() + ") / add(0, 99) → " + old
                + " get(0)=" + old.get(0) + " pop=" + old.pop());

        // ⑤ null: ArrayDeque는 거부, LinkedList는 받아서 poll의 null이 모호해져요
        Queue<String> ll = new LinkedList<>();
        ll.offer(null);
        System.out.println("⑤ ArrayDeque.offer(null) → " + attempt(() -> new ArrayDeque<String>().offer(null))
                + " / LinkedList.offer(null) 후 poll=" + ll.poll() + " size=" + ll.size() + " (꺼낸 null인지 빈 큐인지 구별 불가)");

        // ⑥ 원형 버퍼 속 들여다보기 (칸 8개)
        ArrayDeque<String> d = new ArrayDeque<>(7);
        show("new ArrayDeque<>(7)", d);
        for (String s : List.of("A", "B", "C", "D")) d.addLast(s);
        show("addLast A,B,C,D", d);
        d.pollFirst(); d.pollFirst();
        show("pollFirst ×2", d);
        for (String s : List.of("E", "F", "G", "H")) d.addLast(s);
        show("addLast E,F,G,H", d);
        d.addFirst("Z");
        show("addFirst Z", d);
        d.addLast("I");
        show("addLast I (가득 → grow)", d);

        // ⑦ 21: Deque는 SequencedCollection — reversed()는 뷰
        Deque<String> abc = new ArrayDeque<>(List.of("A", "B", "C"));
        Deque<String> rev = abc.reversed();
        rev.addFirst("Z");
        StringBuilder desc = new StringBuilder();
        for (Iterator<String> it = abc.descendingIterator(); it.hasNext(); ) desc.append(it.next());
        System.out.println("⑦ reversed()=" + rev + " → 뷰에 addFirst(Z) 후 원본 " + abc + " / descendingIterator " + desc);

        // ⑧ 가운데를 지우면 짧은 쪽을 당겨요
        ArrayDeque<String> mid = new ArrayDeque<>(7);
        for (String s : List.of("A", "B", "C", "D", "E", "F")) mid.addLast(s);
        mid.remove("B");
        show("⑧", "[A..F]에서 remove(B)", mid);
    }

    static void show(String label, ArrayDeque<?> d) throws Exception { show("⑥", label, d); }

    static void show(String no, String label, ArrayDeque<?> d) throws Exception {
        Object[] es = (Object[]) get(d, "elements");
        StringBuilder sb = new StringBuilder();
        for (Object o : es) sb.append(o == null ? "_" : o).append(' ');
        System.out.printf("%s %-22s 칸[%s] head=%d tail=%d 길이=%d → %s%n", no, label, sb.toString().trim(), get(d, "head"), get(d, "tail"), es.length, d);
    }

    static Object get(Object o, String name) throws Exception {
        Field f = ArrayDeque.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}

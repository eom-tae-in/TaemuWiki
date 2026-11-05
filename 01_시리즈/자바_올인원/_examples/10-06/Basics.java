import java.util.*;

/** LinkedList는 List이면서 Deque — 양 끝 연산, null 허용, 거꾸로 돌기 */
public class Basics {
    public static void main(String[] args) {
        LinkedList<String> l = new LinkedList<>(List.of("나", "다"));
        l.addFirst("가"); l.addLast("라");
        System.out.println("① addFirst·addLast → " + l + ", getFirst=" + l.getFirst() + ", getLast=" + l.getLast());
        l.push("0"); String popped = l.pop();
        System.out.println("② push·pop(스택처럼 앞에서) → pop=" + popped + ", pollLast=" + l.pollLast() + " → " + l);

        l.add(null);
        System.out.println("③ LinkedList.add(null) → " + l + " (null 허용)");
        try { new ArrayDeque<String>().add(null); }
        catch (NullPointerException e) { System.out.println("   ArrayDeque.add(null) → NullPointerException (poll()의 null이 '비었음' 신호라서)"); }

        StringBuilder sb = new StringBuilder();
        for (Iterator<String> it = l.descendingIterator(); it.hasNext(); ) sb.append(it.next()).append(' ');
        System.out.println("④ descendingIterator → " + sb.toString().trim() + " / reversed()(21) → " + l.reversed());

        LinkedList<Integer> nums = new LinkedList<>(List.of(1, 2, 3, 2, 1));
        nums.removeLastOccurrence(1);
        System.out.println("⑤ removeLastOccurrence(1) → " + nums + ", indexOf(2)=" + nums.indexOf(2) + ", lastIndexOf(2)=" + nums.lastIndexOf(2));
    }
}

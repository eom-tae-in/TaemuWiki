import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.TreeSet;

public class Quiz {
    public static void main(String[] args) {
        PriorityQueue<Integer> pq = new PriorityQueue<>(List.of(5, 1, 4, 2, 3));
        StringBuilder polled = new StringBuilder();
        String before = pq.toString();
        while (!pq.isEmpty()) polled.append(pq.poll());
        System.out.println(before + " " + polled);

        TreeSet<Integer> ts = new TreeSet<>(List.of(50, 10, 40, 20));
        System.out.println(ts + " " + ts.ceiling(25) + " " + ts.floor(5) + " " + ts.headSet(40) + " " + ts.descendingSet().first());

        ArrayDeque<Integer> dq = new ArrayDeque<>();
        for (int i = 1; i <= 3; i++) { dq.offerFirst(i); dq.offerLast(i * 10); }
        System.out.println(dq + " " + dq.pollFirst() + " " + dq.pollLast() + " " + dq.size());

        List<Integer> al = new ArrayList<>(List.of(1, 2, 3, 4, 5));
        al.subList(1, 3).clear();
        System.out.println(al + " " + al.indexOf(4) + " " + List.of(3, 1, 2).stream().sorted().toList());
    }
}

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

public class Quiz {
    public static void main(String[] args) {
        TreeMap<Integer, String> tm = new TreeMap<>(Map.of(10, "a", 20, "b", 30, "c"));
        System.out.println(tm.floorKey(25) + " " + tm.ceilingKey(25) + " " + tm.higherKey(30) + " " + tm.headMap(20).keySet() + " " + tm.firstEntry().getValue());

        PriorityQueue<int[]> pq = new PriorityQueue<>((p, q) -> p[1] != q[1] ? Integer.compare(p[1], q[1]) : Integer.compare(q[0], p[0]));
        pq.add(new int[]{1, 5});
        pq.add(new int[]{2, 3});
        pq.add(new int[]{3, 3});
        pq.add(new int[]{4, 9});
        StringBuilder sb = new StringBuilder();
        while (!pq.isEmpty()) sb.append(pq.poll()[0]);
        System.out.println(sb);

        Deque<Integer> dq = new ArrayDeque<>();
        dq.push(1);
        dq.push(2);
        dq.offer(3);
        dq.offerFirst(4);
        System.out.println(dq + " " + dq.peekFirst() + " " + dq.peekLast() + " " + dq.pop());

        int[] cnt = new int[26];
        for (char ch : "banana".toCharArray()) cnt[ch - 'a']++;
        System.out.println(cnt[0] + " " + cnt['n' - 'a'] + " " + Arrays.binarySearch(new int[]{1, 3, 5}, 0)
                + " " + Integer.toBinaryString(10) + " " + Integer.bitCount(255) + " " + (1 << 10));
    }
}

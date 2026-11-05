import java.lang.reflect.Field;
import java.util.*;

/** 10-15 PriorityQueue와 힙 — ①~⑦. 실행: java --add-opens java.base/java.util=ALL-UNNAMED -cp out PQDemo */
public class PQDemo {
    record Task(String name, int priority) {}

    static final class Job {                    // ⑥ 우선순위를 바꿀 수 있는(가변) 원소
        final String name; int priority;
        Job(String name, int priority) { this.name = name; this.priority = priority; }
        @Override public String toString() { return name + priority; }
    }

    public static void main(String[] args) throws Exception {
        // ① 기본: 가장 작은 것부터, 비교자로 가장 큰 것부터
        PriorityQueue<Integer> min = new PriorityQueue<>(List.of(5, 1, 8, 3, 9, 2));
        PriorityQueue<Integer> max = new PriorityQueue<>(Comparator.reverseOrder());
        max.addAll(List.of(5, 1, 8, 3, 9, 2));
        System.out.println("① 최소 힙 poll 순서 → " + drain(new PriorityQueue<>(min)) + " / 최대 힙 → " + drain(max));

        // ② 출력·반복 순서는 정렬 순서가 아니에요 (배열 순서)
        PriorityQueue<Integer> pq = new PriorityQueue<>();
        for (int v : new int[]{1, 3, 2, 7, 4, 5}) pq.offer(v);
        System.out.println("② toString → " + pq + " / poll 순서 → " + drain(new PriorityQueue<>(pq)));

        // ③ 배열 속 추적: offer(0) → siftUp, poll() → siftDown
        System.out.println("③ 처음        queue = " + arr(pq));
        pq.offer(0);
        System.out.println("③ offer(0) 후 queue = " + arr(pq));
        int top = pq.poll();
        System.out.println("③ poll()=" + top + " 후 queue = " + arr(pq));

        // ④ 같은 우선순위는 들어온 순서를 지키지 않아요(불안정)
        PriorityQueue<Task> tasks = new PriorityQueue<>(Comparator.comparingInt(Task::priority));
        for (String s : List.of("A", "B", "C", "D", "E", "F")) tasks.offer(new Task(s, 1));
        tasks.offer(new Task("급함", 0));
        StringBuilder sb = new StringBuilder();
        while (!tasks.isEmpty()) sb.append(tasks.poll().name()).append(' ');
        System.out.println("④ 우선순위 1인 A~F를 넣고 0인 '급함'을 넣은 뒤 poll → " + sb.toString().trim());

        // ⑤ 상위 k개: 크기 k짜리 최소 힙
        int[] data = new int[1_000_000];
        int x = 2463534;
        for (int i = 0; i < data.length; i++) { x ^= x << 13; x ^= x >>> 17; x ^= x << 5; data[i] = x; }
        PriorityQueue<Integer> topK = new PriorityQueue<>();
        for (int v : data) {
            if (topK.size() < 5) topK.offer(v);
            else if (v > topK.peek()) { topK.poll(); topK.offer(v); }
        }
        List<Integer> best = new ArrayList<>(topK);
        best.sort(Comparator.reverseOrder());
        int[] sorted = data.clone();
        Arrays.sort(sorted);
        System.out.println("⑤ 100만 개 중 상위 5 (힙) → " + best + " / 정렬로 확인 → "
                + List.of(sorted[sorted.length - 1], sorted[sorted.length - 2], sorted[sorted.length - 3], sorted[sorted.length - 4], sorted[sorted.length - 5]));

        // ⑥ 안에 든 원소의 우선순위를 바꾸면 힙이 깨져요
        PriorityQueue<Job> jobs = new PriorityQueue<>(Comparator.comparingInt((Job j) -> j.priority));
        Job a = new Job("a", 1), b = new Job("b", 2), c = new Job("c", 3), d = new Job("d", 4);
        jobs.addAll(List.of(a, b, c, d));
        d.priority = 0;                      // 넣은 뒤에 바꿈
        System.out.println("⑥ d를 0으로 바꾼 뒤 peek → " + jobs.peek() + " / poll 순서 → " + drainJobs(jobs));

        // ⑦ null과 Comparable이 아닌 원소
        System.out.println("⑦ offer(null) → " + attempt(() -> new PriorityQueue<Integer>().offer(null))
                + " / 비교 불가 원소 하나 offer → " + attempt(() -> new PriorityQueue<Object>().offer(new Object())));
    }

    static <T> String drain(PriorityQueue<T> q) {
        StringBuilder sb = new StringBuilder();
        while (!q.isEmpty()) sb.append(q.poll()).append(' ');
        return sb.toString().trim();
    }

    static String drainJobs(PriorityQueue<Job> q) {
        StringBuilder sb = new StringBuilder();
        while (!q.isEmpty()) sb.append(q.poll()).append(' ');
        return sb.toString().trim();
    }

    static String arr(PriorityQueue<?> q) throws Exception {
        Field f = PriorityQueue.class.getDeclaredField("queue");
        f.setAccessible(true);
        Object[] es = (Object[]) f.get(q);
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < q.size(); i++) sb.append(i == 0 ? "" : ", ").append(es[i]);
        return sb.append("] (배열 길이 ").append(es.length).append(")").toString();
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}

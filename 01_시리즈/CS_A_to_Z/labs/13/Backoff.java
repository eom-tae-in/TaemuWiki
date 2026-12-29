import java.util.*;

/** 서버가 2초 동안 멈췄다가 살아났을 때, 손님 1,000명의 재시도 방법에 따라 서버가 받는 요청이 어떻게 달라지는지 계산해요. 모의실험이에요. */
public class Backoff {
    static final int CLIENTS = 1000, CAPACITY = 100, STEP_MS = 100, DOWN_UNTIL = 2000;   // 0.1초에 100건까지 처리

    interface Wait { int ms(int attempt, Random r); }

    static void run(String name, Wait wait, int maxAttempts) {
        Random random = new Random(7);
        TreeMap<Integer, Integer> none = new TreeMap<>();
        PriorityQueue<int[]> queue = new PriorityQueue<>(Comparator.comparingInt(a -> a[0]));   // {시각, 몇 번째 시도}
        for (int i = 0; i < CLIENTS; i++) queue.add(new int[] {random.nextInt(100), 1});
        int sent = 0, peakAfter = 0, done = 0, gaveUp = 0, last = 0;
        for (int now = 0; !queue.isEmpty(); now += STEP_MS) {
            int arrived = 0, served = 0;
            List<int[]> again = new ArrayList<>();
            while (!queue.isEmpty() && queue.peek()[0] < now + STEP_MS) {
                int[] c = queue.poll();
                arrived++; sent++;
                if (now >= DOWN_UNTIL && served < CAPACITY) { served++; done++; last = now; }
                else if (c[1] == maxAttempts) gaveUp++;
                else again.add(new int[] {now + STEP_MS + wait.ms(c[1], random), c[1] + 1});
            }
            queue.addAll(again);
            if (now >= DOWN_UNTIL) peakAfter = Math.max(peakAfter, arrived);
        }
        System.out.printf("%-28s 보낸 요청 %,6d  살아난 뒤 0.1초 최대 %,5d (한도 %d)  성공 %,5d  포기 %d  마지막 성공 %.1f초%n",
            name, sent, peakAfter, CAPACITY, done, gaveUp, last / 1000.0);
    }

    public static void main(String[] args) {
        int base = 100, cap = 5000;
        run("바로 다시", (n, r) -> 0, 1000);
        run("1초마다", (n, r) -> 1000, 1000);
        run("두 배씩 늘리기", (n, r) -> Math.min(cap, base << Math.min(n, 10)), 1000);
        run("두 배 + 무작위(지터)", (n, r) -> r.nextInt(Math.min(cap, base << Math.min(n, 10)) + 1), 1000);
        run("두 배 + 무작위, 4번까지", (n, r) -> r.nextInt(Math.min(cap, base << Math.min(n, 10)) + 1), 4);
    }
}

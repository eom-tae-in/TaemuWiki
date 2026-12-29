import java.util.*;

/** 같은 문제를 그리디, 백트래킹, DP로 풀어 답과 일의 양을 비교해요. 순서 정하기와 최소 신장 트리도 있어요. */
public class Choose {
    static long steps;

    static int greedy(int[] coins, int amount) {               // 큰 것부터 집기
        int used = 0;
        for (int i = coins.length - 1; i >= 0; i--) while (amount >= coins[i]) { amount -= coins[i]; used++; }
        return amount == 0 ? used : -1;
    }

    static int tryAll(int[] coins, int amount) {               // 모든 조합
        steps++;
        if (amount == 0) return 0;
        int best = Integer.MAX_VALUE;
        for (int c : coins) if (c <= amount) {
            int rest = tryAll(coins, amount - c);
            if (rest != Integer.MAX_VALUE) best = Math.min(best, rest + 1);
        }
        return best;
    }

    // region dp
    /** need[m] = m을 만드는 데 필요한 최소 장수. 작은 금액부터 채워요. */
    static int[] table(int[] coins, int amount) {
        int[] need = new int[amount + 1];
        Arrays.fill(need, Integer.MAX_VALUE);
        need[0] = 0;
        for (int m = 1; m <= amount; m++)
            for (int c : coins) {
                steps++;
                if (c <= m && need[m - c] != Integer.MAX_VALUE) need[m] = Math.min(need[m], need[m - c] + 1);
            }
        return need;
    }
    // endregion

    // region topo
    /** 먼저 할 일이 없는 것부터 꺼내요. 다 못 꺼내면 서로를 기다리는 고리가 있어요. */
    static List<String> order(Map<String, List<String>> next) {
        Map<String, Integer> waiting = new TreeMap<>();
        next.forEach((from, tos) -> { waiting.putIfAbsent(from, 0); for (String to : tos) waiting.merge(to, 1, Integer::sum); });
        PriorityQueue<String> ready = new PriorityQueue<>();
        waiting.forEach((v, count) -> { if (count == 0) ready.add(v); });
        List<String> out = new ArrayList<>();
        while (!ready.isEmpty()) {
            String v = ready.poll();
            out.add(v);
            for (String to : next.getOrDefault(v, List.of())) if (waiting.merge(to, -1, Integer::sum) == 0) ready.add(to);
        }
        return out.size() == waiting.size() ? out : null;
    }
    // endregion

    // region kruskal
    record Road(String a, String b, int cost) {}

    /** 싼 길부터 보면서, 이미 이어진 두 곳을 잇는 길은 버려요. */
    static List<Road> cheapestNetwork(List<Road> roads) {
        Map<String, String> parent = new HashMap<>();
        for (Road r : roads) { parent.put(r.a(), r.a()); parent.put(r.b(), r.b()); }
        List<Road> picked = new ArrayList<>();
        for (Road r : roads.stream().sorted(Comparator.comparingInt(Road::cost)).toList()) {
            String ra = root(parent, r.a()), rb = root(parent, r.b());
            if (ra.equals(rb)) continue;                 // 고리가 생겨요
            parent.put(ra, rb);
            picked.add(r);
        }
        return picked;
    }
    // endregion
    static String root(Map<String, String> p, String v) { while (!p.get(v).equals(v)) v = p.get(v); return v; }

    static List<int[]> maxBookings(int[][] wants) {      // 일찍 끝나는 것부터
        int[][] s = wants.clone(); Arrays.sort(s, Comparator.comparingInt(w -> w[1]));
        List<int[]> out = new ArrayList<>(); int end = Integer.MIN_VALUE;
        for (int[] w : s) if (w[0] >= end) { out.add(w); end = w[1]; }
        return out;
    }

    public static void main(String[] args) {
        int[] coins = {1, 3, 4};
        System.out.println("[1] 1, 3, 4시간 이용권으로 정확히 6시간 채우기. 장수를 가장 적게");
        System.out.println("  큰 것부터 집기(그리디) " + greedy(coins, 6) + "장 (4+1+1)");
        System.out.println("  DP                     " + table(coins, 6)[6] + "장 (3+3)");
        System.out.println("  표 need[0..6] = " + Arrays.toString(table(coins, 6)));
        System.out.println("\n[2] 일의 양. 만들 시간을 늘리면");
        for (int m : new int[]{10, 20, 30, 40}) {
            steps = 0; int a = tryAll(coins, m); long all = steps;
            steps = 0; int b = table(coins, m)[m];
            System.out.printf("  %2d시간  모든 조합 %,14d번, DP %,4d번, 답 %d = %d%n", m, all, steps, a, b);
        }
        System.out.println("\n[3] 그리디가 맞는 문제. 자전거 한 대에 겹치지 않는 예약을 가장 많이");
        StringBuilder sb = new StringBuilder();
        for (int[] w : maxBookings(new int[][]{{9, 12}, {9, 10}, {10, 11}, {11, 13}, {12, 14}})) sb.append(w[0] + "~" + w[1] + "시 ");
        System.out.println("  고른 예약 " + sb.toString().trim());

        System.out.println("\n[4] 배포 순서 정하기");
        Map<String, List<String>> next = new TreeMap<>(Map.of("DB 스키마", List.of("대여 API"), "공통 모듈", List.of("대여 API", "통계 작업"), "대여 API", List.of("앱 화면")));
        System.out.println("  " + order(next));
        next.put("앱 화면", List.of("공통 모듈"));
        System.out.println("  앱 화면이 끝나야 공통 모듈을 할 수 있다면: " + (order(next) == null ? "순서를 정할 수 없음(고리가 있음)" : "?"));

        System.out.println("\n[5] 대여소를 모두 잇는 가장 싼 통신선");
        List<Road> net = cheapestNetwork(List.of(new Road("A", "B", 4), new Road("B", "C", 8), new Road("A", "C", 3), new Road("C", "D", 2), new Road("B", "D", 7)));
        System.out.println("  " + net.stream().map(r -> r.a() + "-" + r.b() + "(" + r.cost() + ")").toList() + ", 합 " + net.stream().mapToInt(Road::cost).sum());
    }
}

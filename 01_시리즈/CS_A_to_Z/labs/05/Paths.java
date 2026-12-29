import java.util.*;

/** 같은 그래프에서 최소 간선 수와 최소 비용이 다르다는 것을 확인해요. */
public class Paths {
    record Edge(String to, int cost) {}
    record Result(List<String> path, int edges, int cost) {
        static final Result NONE = new Result(List.of(), -1, -1);
        @Override public String toString() { return path.isEmpty() ? "갈 수 없음" : String.join("→", path) + "  간선 " + edges + "개, 비용 " + cost; }
    }

    static Map<String, List<Edge>> graph(String text) {
        Map<String, List<Edge>> g = new TreeMap<>();
        for (String s : text.trim().split("\\s+")) {
            if (s.isEmpty()) continue;
            String[] p = s.split("[>:]");
            g.computeIfAbsent(p[0], k -> new ArrayList<>()).add(new Edge(p[1], Integer.parseInt(p[2])));
            g.computeIfAbsent(p[1], k -> new ArrayList<>());
        }
        return g;
    }

    // region bfs
    /** 간선 수가 가장 적은 길. 먼저 발견한 점이 더 가까운 점이에요. */
    static Result bfs(Map<String, List<Edge>> g, String s, String t) {
        if (!g.containsKey(s) || !g.containsKey(t)) return Result.NONE;
        // 누구를 거쳐 처음 왔나
        Map<String, String> from = new HashMap<>(Map.of(s, s));
        Deque<String> queue = new ArrayDeque<>(List.of(s));
        while (!queue.isEmpty()) {
            String u = queue.poll();
            if (u.equals(t)) break;
            for (Edge e : g.get(u))
                // 처음 본 점만
                if (from.putIfAbsent(e.to(), u) == null) queue.add(e.to());
        }
        return trace(g, from, s, t);
    }
    // endregion

    // region dijkstra
    /** 비용이 가장 적은 길. 모든 비용이 0 이상일 때만 맞아요. */
    static Result dijkstra(Map<String, List<Edge>> g, String s, String t, boolean log) {
        if (!g.containsKey(s) || !g.containsKey(t)) return Result.NONE;
        Map<String, Integer> best = new HashMap<>(Map.of(s, 0));
        Map<String, String> from = new HashMap<>(Map.of(s, s));
        Set<String> done = new LinkedHashSet<>();
        record Item(String at, int cost) {}
        PriorityQueue<Item> pq = new PriorityQueue<>(Comparator.comparingInt(Item::cost).thenComparing(Item::at));
        pq.add(new Item(s, 0));
        while (!pq.isEmpty()) {
            Item it = pq.poll();
            // 이미 확정한 점의 낡은 기록
            if (!done.add(it.at())) continue;
            for (Edge e : g.get(it.at())) {
                int cost = it.cost() + e.cost();
                if (!done.contains(e.to()) && cost < best.getOrDefault(e.to(), Integer.MAX_VALUE)) {
                    best.put(e.to(), cost);
                    from.put(e.to(), it.at());
                    // 낡은 기록은 지우지 않고 나중에 무시해요
                    pq.add(new Item(e.to(), cost));
                }
            }
            if (log) System.out.printf("  %s 확정(비용 %d)  지금까지의 최소 %s%n", it.at(), it.cost(), new TreeMap<>(best));
            if (it.at().equals(t)) break;
        }
        return trace(g, from, s, t);
    }
    // endregion

    static Result trace(Map<String, List<Edge>> g, Map<String, String> from, String s, String t) {
        if (!from.containsKey(t)) return Result.NONE;
        LinkedList<String> path = new LinkedList<>(List.of(t));
        while (!path.getFirst().equals(s)) path.addFirst(from.get(path.getFirst()));
        int cost = 0;
        for (int i = 0; i + 1 < path.size(); i++) { String b = path.get(i + 1); cost += g.get(path.get(i)).stream().filter(e -> e.to().equals(b)).mapToInt(Edge::cost).min().orElseThrow(); }
        return new Result(List.copyOf(path), path.size() - 1, cost);
    }

    // region bellman
    /** 음수 비용이 있어도 맞아요. 도는 것만으로 비용이 끝없이 주는 고리가 있으면 알려 줘요. */
    static String bellmanFord(Map<String, List<Edge>> g, String s, String t) {
        Map<String, Integer> best = new HashMap<>(Map.of(s, 0));
        for (int round = 1; round <= g.size(); round++) {
            boolean changed = false;
            for (var u : g.entrySet()) {
                Integer base = best.get(u.getKey());
                if (base == null) continue;
                for (Edge e : u.getValue())
                    if (base + e.cost() < best.getOrDefault(e.to(), Integer.MAX_VALUE)) { best.put(e.to(), base + e.cost()); changed = true; }
            }
            if (!changed) return best.containsKey(t) ? "비용 " + best.get(t) : "갈 수 없음";
        }
        // 점의 수만큼 돌았는데도 계속 줄어요
        return "음수 고리가 있어서 최소가 없음";
    }
    // endregion

    static int brute(Map<String, List<Edge>> g, String u, String t, Set<String> seen, boolean countEdges) {
        if (u.equals(t)) return 0;
        int best = Integer.MAX_VALUE;
        for (Edge e : g.get(u)) if (seen.add(e.to())) {
            int rest = brute(g, e.to(), t, seen, countEdges);
            if (rest != Integer.MAX_VALUE) best = Math.min(best, rest + (countEdges ? 1 : e.cost()));
            seen.remove(e.to());
        }
        return best;
    }

    public static void main(String[] args) {
        var g = graph("S>T:9 S>A:2 A>B:2 B>T:2");
        System.out.println("[1] 기준 그래프  S→T(9) S→A(2) A→B(2) B→T(2)");
        System.out.println("  BFS        " + bfs(g, "S", "T"));
        System.out.println("  다익스트라 " + dijkstra(g, "S", "T", false));
        System.out.println("\n[2] 다익스트라가 점을 확정하는 순서");
        dijkstra(g, "S", "T", true);

        System.out.println("\n[3] 경계 조건");
        System.out.println("  빈 그래프          " + dijkstra(new TreeMap<>(), "S", "T", false));
        System.out.println("  출발과 도착이 같음 " + dijkstra(g, "S", "S", false));
        System.out.println("  길이 없음 (T에서 S)  " + dijkstra(g, "T", "S", false));
        var tie = graph("S>A:1 S>B:1 A>T:1 B>T:1");
        System.out.println("  비용이 같은 길 둘  " + dijkstra(tie, "S", "T", false) + "  (이름이 앞선 쪽을 고르기로 정함)");

        System.out.println("\n[4] 음수 비용  S→A(2) S→B(5) B→A(-4) A→T(1)");
        var neg = graph("S>A:2 S>B:5 B>A:-4 A>T:1");
        System.out.println("  다익스트라 " + dijkstra(neg, "S", "T", false) + "   ← 틀림");
        System.out.println("  벨만-포드  " + bellmanFord(neg, "S", "T") + " (S→B→A→T)");
        System.out.println("  음수 고리  " + bellmanFord(graph("S>A:1 A>B:-3 B>A:1 B>T:1"), "S", "T"));

        Random r = new Random(5);
        int same = 0, total = 2000;
        for (int i = 0; i < total; i++) {
            StringBuilder sb = new StringBuilder("S>P0:1 P0>S:1 P1>T:1 ");
            String[] v = {"S", "P0", "P1", "P2", "T"};
            for (String a : v) for (String b : v) if (!a.equals(b) && r.nextInt(3) == 0) sb.append(a + ">" + b + ":" + r.nextInt(10) + " ");
            var h = graph(sb.toString());
            int slowCost = brute(h, "S", "T", new HashSet<>(Set.of("S")), false), slowEdges = brute(h, "S", "T", new HashSet<>(Set.of("S")), true);
            Result d = dijkstra(h, "S", "T", false), b = bfs(h, "S", "T");
            boolean okD = slowCost == Integer.MAX_VALUE ? d == Result.NONE : d.cost() == slowCost;
            boolean okB = slowEdges == Integer.MAX_VALUE ? b == Result.NONE : b.edges() == slowEdges;
            if (okD && okB) same++;
        }
        System.out.println("\n[5] 무작위 그래프 " + total + "개에서 모든 길을 다 가 본 정답과 비교: " + same + "개 일치");
    }
}

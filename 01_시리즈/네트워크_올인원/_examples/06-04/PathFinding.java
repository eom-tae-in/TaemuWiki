import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

/** 같은 네트워크에서 두 가지 라우팅 알고리즘을 돌려 봐요. 링크 상태(다익스트라)와 거리 벡터(이웃에게 물려받기)예요. */
public class PathFinding {
    static final int INFINITY = 16;                                      // RIP가 "못 간다"로 쓰는 값

    public static void main(String[] args) {
        Map<String, Map<String, Integer>> net = new TreeMap<>();
        link(net, "A", "B", 1); link(net, "B", "C", 1); link(net, "A", "D", 5); link(net, "C", "D", 1);
        System.out.println("== 링크 상태: A가 전체 지도를 보고 계산해요");
        dijkstra(net, "A");

        System.out.println("\n== 거리 벡터: 이웃의 표만 보고 채워 가요");
        distanceVector(net);

        System.out.println("\n== 무한대로 세기: X - Y - Z에서 X가 사라졌을 때 (이웃에게서 배운 것을 그 이웃에게 되돌려 알려요)");
        countToInfinity(false);
        System.out.println("\n== 같은 상황에 수평 분할을 켰을 때");
        countToInfinity(true);
    }

    static void link(Map<String, Map<String, Integer>> net, String a, String b, int cost) {
        net.computeIfAbsent(a, k -> new TreeMap<>()).put(b, cost);
        net.computeIfAbsent(b, k -> new TreeMap<>()).put(a, cost);
    }

    static void dijkstra(Map<String, Map<String, Integer>> net, String start) {
        record Item(String node, int cost, String path) {}
        PriorityQueue<Item> queue = new PriorityQueue<>((x, y) -> x.cost - y.cost);
        Map<String, Integer> done = new HashMap<>();
        queue.add(new Item(start, 0, start));
        while (!queue.isEmpty()) {
            Item item = queue.poll();
            if (done.putIfAbsent(item.node, item.cost) != null) continue;                 // 더 싼 길로 이미 확정됐어요
            System.out.printf("  확정 %s 비용 %d 길 %s%n", item.node, item.cost, item.path);
            net.get(item.node).forEach((next, cost) -> queue.add(new Item(next, item.cost + cost, item.path + ">" + next)));
        }
    }

    static void distanceVector(Map<String, Map<String, Integer>> net) {
        List<String> names = new ArrayList<>(net.keySet());
        Map<String, Map<String, Integer>> tables = new TreeMap<>();
        for (String n : names) tables.put(n, new TreeMap<>(Map.of(n, 0)));
        for (int round = 0; ; round++) {
            System.out.printf("  %d번 교환한 뒤 A의 표 %s%n", round, tables.get("A"));
            Map<String, Map<String, Integer>> next = new TreeMap<>();
            boolean changed = false;
            for (String me : names) {
                Map<String, Integer> mine = new TreeMap<>(tables.get(me));
                net.get(me).forEach((neighbor, cost) ->
                        tables.get(neighbor).forEach((dest, d) -> mine.merge(dest, d + cost, Math::min)));
                changed |= !mine.equals(tables.get(me));
                next.put(me, mine);
            }
            if (!changed) break;
            tables.putAll(next);
        }
    }

    static void countToInfinity(boolean splitHorizon) {
        int y = INFINITY, z = 2;                                           // Y는 X를 잃었고, Z는 아직 "Y를 거쳐 2"라고 알아요
        System.out.printf("  X까지의 거리: Y=%s Z=%s%n", show(y), show(z));
        for (int round = 1; y < INFINITY || z < INFINITY; round++) {
            int heardFromZ = splitHorizon ? INFINITY : z;                    // 수평 분할이면 Z는 Y에게 배운 길을 Y에게 말하지 않아요
            y = Math.min(INFINITY, heardFromZ + 1);
            z = Math.min(INFINITY, y + 1);
            System.out.printf("  %d번째 교환: Y=%s Z=%s%n", round, show(y), show(z));
        }
    }

    static String show(int d) { return d >= INFINITY ? "못 감" : String.valueOf(d); }
}

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 최장 접두사 일치를 두 가지 방법으로 해 봐요. 하나는 눈으로 읽는 표, 하나는 비트를 따라 내려가는 나무(트라이)예요. */
public class RouteTable {
    record Route(int network, int length, String nextHop) {
        boolean matches(int ip) { return length == 0 || (ip ^ network) >>> (32 - length) == 0; }     // 앞의 length비트만 비교해요
        @Override public String toString() { return text(network) + "/" + length + " -> " + nextHop; }
    }

    static class Node { Node zero, one; Route route; }

    final List<Route> routes = new ArrayList<>();
    final Node root = new Node();

    void add(String cidr, String nextHop) {
        String[] p = cidr.split("/");
        int length = Integer.parseInt(p[1]);
        int mask = length == 0 ? 0 : -1 << (32 - length);
        Route route = new Route(parse(p[0]) & mask, length, nextHop);
        routes.add(route);
        Node node = root;
        for (int i = 0; i < length; i++) {
            boolean one = (route.network >>> (31 - i) & 1) == 1;
            if (one) node = node.one == null ? node.one = new Node() : node.one;
            else node = node.zero == null ? node.zero = new Node() : node.zero;
        }
        node.route = route;
    }

    Route byList(int ip) { return routes.stream().filter(r -> r.matches(ip)).max(Comparator.comparingInt(Route::length)).orElse(null); }

    Route byTrie(int ip) {
        Node node = root;
        Route best = null;
        for (int i = 0; node != null; i++) {
            if (node.route != null) best = node.route;                 // 더 깊은 곳에서 찾을수록 더 구체적인 경로예요
            if (i == 32) break;
            node = (ip >>> (31 - i) & 1) == 1 ? node.one : node.zero;
        }
        return best;
    }

    public static void main(String[] args) {
        RouteTable table = new RouteTable();
        table.add("0.0.0.0/0", "nat-gateway");
        table.add("10.0.0.0/16", "local");
        table.add("10.0.0.0/8", "transit-gateway");
        table.add("10.20.0.0/16", "peering");
        table.add("10.20.30.0/24", "vpn");
        String[] targets = args.length > 0 ? args : new String[]{"10.0.20.40", "10.20.30.7", "10.20.31.7", "10.99.1.1", "198.51.100.10"};
        for (String target : targets) {
            int ip = parse(target);
            List<Route> all = table.routes.stream().filter(r -> r.matches(ip)).toList();
            System.out.printf("%-15s 맞는 경로 %s%n%15s 고른 경로 %s (두 방법이 같은가: %s)%n",
                    target, all, "", table.byTrie(ip), table.byList(ip) == table.byTrie(ip));
        }
    }

    static int parse(String ip) {
        int v = 0;
        for (String s : ip.split("\\.")) v = v << 8 | Integer.parseInt(s);
        return v;
    }

    static String text(int ip) { return (ip >>> 24) + "." + (ip >>> 16 & 255) + "." + (ip >>> 8 & 255) + "." + (ip & 255); }
}

import java.util.*;

/** CIDR 계산과 가장 길게 맞는 길 고르기예요. */
public class Cidr {
    // region cidr
    static int ip(String s) { int v = 0; for (String p : s.split("\\.")) v = v << 8 | Integer.parseInt(p); return v; }
    static int mask(int bits) { return bits == 0 ? 0 : -1 << (32 - bits); }

    static boolean contains(String cidr, String addr) {
        String[] c = cidr.split("/");
        int m = mask(Integer.parseInt(c[1]));
        return (ip(c[0]) & m) == (ip(addr) & m);          // 앞부분만 남기고 비교해요
    }

    /** 맞는 길이 여럿이면 앞부분이 가장 긴, 곧 가장 좁은 길을 골라요. */
    static String route(Map<String, String> table, String addr) {
        return table.entrySet().stream().filter(e -> contains(e.getKey(), addr))
                .max(Comparator.comparingInt(e -> Integer.parseInt(e.getKey().split("/")[1])))
                .map(e -> e.getKey() + " → " + e.getValue()).orElse("길이 없음");
    }
    // endregion

    static String text(int v) { return (v >>> 24) + "." + (v >>> 16 & 255) + "." + (v >>> 8 & 255) + "." + (v & 255); }

    public static void main(String[] args) {
        for (String c : List.of("10.0.2.0/24", "10.0.2.64/26", "10.0.0.0/16")) {
            int bits = Integer.parseInt(c.split("/")[1]), base = ip(c.split("/")[0]) & mask(bits);
            System.out.printf("%-14s %s ~ %s  주소 %,d개%n", c, text(base), text(base | ~mask(bits)), 1L << (32 - bits));
        }
        System.out.println("10.0.2.130이 10.0.2.0/24 안에 있나? " + contains("10.0.2.0/24", "10.0.2.130"));
        System.out.println("10.0.2.130이 10.0.2.64/26 안에 있나? " + contains("10.0.2.64/26", "10.0.2.130"));
        Map<String, String> table = new LinkedHashMap<>();
        table.put("0.0.0.0/0", "인터넷 게이트웨이"); table.put("10.0.0.0/16", "같은 가상 네트워크"); table.put("10.0.9.0/24", "사내망 연결");
        for (String a : List.of("10.0.2.15", "10.0.9.7", "203.0.113.5")) System.out.println(a + "  " + route(table, a));
    }
}

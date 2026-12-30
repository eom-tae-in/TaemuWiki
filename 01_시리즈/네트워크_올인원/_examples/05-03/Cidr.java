/** CIDR 표기 하나를 풀어 네트워크 주소, 브로드캐스트 주소, 쓸 수 있는 주소를 계산해요. */
public class Cidr {
    final int network, prefix;

    Cidr(String text) {
        String[] parts = text.split("/");
        prefix = Integer.parseInt(parts[1]);
        network = parse(parts[0]) & mask();
    }

    int mask() { return prefix == 0 ? 0 : -1 << (32 - prefix); }     // /0에서 32칸 밀기는 자바에서 아무 일도 안 해요
    int last() { return network | ~mask(); }
    long size() { return 1L << (32 - prefix); }
    boolean contains(String ip) { return (parse(ip) & mask()) == network; }

    public static void main(String[] args) {
        String[] targets = args.length > 0 ? args : new String[]{"192.168.0.10/24", "10.0.10.87/24", "172.28.20.130/26", "10.0.0.0/16", "192.0.2.4/31"};
        for (String t : targets) {
            Cidr c = new Cidr(t);
            String usable = c.prefix >= 31 ? "%s ~ %s".formatted(format(c.network), format(c.last()))
                    : "%s ~ %s".formatted(format(c.network + 1), format(c.last() - 1));
            System.out.printf("%-18s 마스크 %-15s 네트워크 %-13s 마지막 %-15s 전체 %,6d개, 장비용 %s%n",
                    t, format(c.mask()), format(c.network), format(c.last()), c.size(), usable);
        }
        Cidr home = new Cidr("192.168.0.0/24");
        System.out.println("\n192.168.0.0/24에 192.168.0.200이 있나? " + home.contains("192.168.0.200"));
        System.out.println("192.168.0.0/24에 192.168.1.10이 있나?  " + home.contains("192.168.1.10"));
    }

    static int parse(String ip) {
        int value = 0;
        for (String part : ip.split("\\.")) value = value << 8 | Integer.parseInt(part);
        return value;
    }

    static String format(int v) { return (v >>> 24) + "." + (v >>> 16 & 255) + "." + (v >>> 8 & 255) + "." + (v & 255); }
}

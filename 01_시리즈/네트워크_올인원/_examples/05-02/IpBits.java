/** IPv4 주소를 이진수와 하나의 정수로 바꿔 봐요. */
public class IpBits {
    public static void main(String[] args) {
        String[] ips = args.length > 0 ? args : new String[]{"192.168.0.10", "10.0.10.87", "172.28.20.1", "255.255.255.0"};
        for (String ip : ips) {
            int value = parse(ip);
            System.out.printf("%-15s = %s = %,d%n", ip, bits(value), Integer.toUnsignedLong(value));
        }
        System.out.println();
        int ip = parse("192.168.0.10"), mask = parse("255.255.255.0");
        System.out.println("  IP          " + bits(ip));
        System.out.println("  마스크      " + bits(mask));
        System.out.println("  AND 결과    " + bits(ip & mask) + " = " + format(ip & mask) + " (네트워크 주소)");
        System.out.println("  OR ~마스크  " + bits(ip | ~mask) + " = " + format(ip | ~mask) + " (브로드캐스트 주소)");
    }

    static int parse(String ip) {
        String[] parts = ip.split("\\.");
        if (parts.length != 4) throw new IllegalArgumentException("숫자 네 개가 필요해요: " + ip);
        int value = 0;
        for (String part : parts) {
            int octet = Integer.parseInt(part);
            if (octet < 0 || octet > 255) throw new IllegalArgumentException("0~255만 돼요: " + part);
            value = value << 8 | octet;
        }
        return value;
    }

    static String format(int value) {
        return (value >>> 24) + "." + (value >>> 16 & 255) + "." + (value >>> 8 & 255) + "." + (value & 255);
    }

    static String bits(int value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 31; i >= 0; i--) {
            sb.append(value >>> i & 1);
            if (i % 8 == 0 && i > 0) sb.append('.');
        }
        return sb.toString();
    }
}

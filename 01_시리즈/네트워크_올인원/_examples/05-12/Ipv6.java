import java.net.InetAddress;
import java.net.UnknownHostException;

/** IPv6 주소를 펼치고, RFC 5952 방식으로 줄이고, 종류를 알려 줘요. */
public class Ipv6 {
    public static void main(String[] args) throws UnknownHostException {
        String[] inputs = args.length > 0 ? args : new String[]{
                "2001:0db8:0000:0000:0000:0000:0000:0001", "2001:DB8:0:1::A", "2001:db8:0:0:1:0:0:1",
                "2001:db8:0:1:1:1:1:1", "fe80::1", "fd12:3456:789a:1::10", "ff02::1", "::1", "::"};
        for (String in : inputs) {
            byte[] b = InetAddress.ofLiteral(in).getAddress();        // 글자 그대로 읽어요. DNS로 묻지 않아요 (Java 22+)
            if (b.length != 16) {
                System.out.printf("%s%n  IPv4로 읽혔어요(%d바이트). ::ffff:0:0/96은 자바가 IPv4로 바꿔요%n", in, b.length);
                continue;
            }
            System.out.printf("%s%n  펼치면  %s%n  줄이면  %s%n  종류    %s%n", in, expand(b), shorten(b), kind(b));
        }
    }

    static int group(byte[] b, int i) { return (b[i * 2] & 0xff) << 8 | b[i * 2 + 1] & 0xff; }

    static String expand(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(i > 0 ? ":" : "").append(String.format("%04x", group(b, i)));
        return sb.toString();
    }

    static String shorten(byte[] b) {
        int bestStart = -1, bestLength = 1;                           // 0이 하나뿐이면 ::로 줄이지 않아요
        for (int i = 0; i < 8; i++) {
            int n = 0;
            while (i + n < 8 && group(b, i + n) == 0) n++;
            if (n > bestLength) { bestStart = i; bestLength = n; }    // 길이가 같으면 앞의 것을 골라요
            i += n;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            if (i == bestStart) {
                sb.append("::");
                i += bestLength - 1;
            } else {
                if (!sb.isEmpty() && sb.charAt(sb.length() - 1) != ':') sb.append(':');
                sb.append(Integer.toHexString(group(b, i)));
            }
        }
        return sb.toString();
    }

    static String kind(byte[] b) {
        int first = group(b, 0);
        boolean zeros = true;
        for (int i = 0; i < 15; i++) zeros &= b[i] == 0;
        if (zeros && b[15] == 0) return "지정하지 않음(::)";
        if (zeros && b[15] == 1) return "루프백";
        if ((first & 0xff00) == 0xff00) return "멀티캐스트, 범위 " + (first & 0xf) + ((first & 0xf) == 2 ? "(같은 링크)" : "");
        if ((first & 0xffc0) == 0xfe80) return "링크 로컬";
        if ((first & 0xfe00) == 0xfc00) return "고유 로컬(ULA)";
        if (first == 0x2001 && group(b, 1) == 0x0db8 || first == 0x3fff && group(b, 1) < 0x1000) return "문서용";
        return (first & 0xe000) == 0x2000 ? "전역 유니캐스트" : "그 밖";
    }
}

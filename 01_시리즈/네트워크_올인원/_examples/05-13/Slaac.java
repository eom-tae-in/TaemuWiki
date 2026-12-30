import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

/** 라우터가 알려 준 앞 64비트에 붙일 뒤 64비트를 세 가지 방법으로 만들어 봐요. */
public class Slaac {
    public static void main(String[] args) throws Exception {
        String mac = args.length > 0 ? args[0] : "00:00:5e:00:53:0a";
        String[] prefixes = {"2001:db8:1:1", "2001:db8:2:7"};          // 집과 카페라고 생각해요
        byte[] secret = "이 컴퓨터만 아는 비밀".getBytes(StandardCharsets.UTF_8);

        for (String prefix : prefixes) {
            System.out.println("앞부분 " + prefix + "::/64");
            print("MAC으로(EUI-64)      ", prefix, eui64(mac));
            print("비밀값으로(RFC 7217)  ", prefix, stable(prefix, secret));
            print("임시(RFC 8981)       ", prefix, random());
        }
        byte[] id = eui64(mac);
        System.out.printf("%n링크 로컬 주소           fe80::%s%n", text(id));
        System.out.printf("요청 노드 멀티캐스트      ff02::1:ff%02x:%02x%02x%n", id[5], id[6], id[7]);
        System.out.printf("그때의 목적지 MAC        33:33:ff:%02x:%02x:%02x%n", id[5], id[6], id[7]);
    }

    static byte[] eui64(String mac) {
        byte[] m = HexFormat.ofDelimiter(":").parseHex(mac);
        return new byte[]{(byte) (m[0] ^ 0x02), m[1], m[2], (byte) 0xff, (byte) 0xfe, m[3], m[4], m[5]};   // 두 번째 낮은 비트를 뒤집고 가운데에 ff fe
    }

    static byte[] stable(String prefix, byte[] secret) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");       // RFC가 정한 함수는 아니고, 조건에 맞는 예시예요
        sha.update((prefix + "|eth0|0|").getBytes(StandardCharsets.UTF_8));
        return java.util.Arrays.copyOf(sha.digest(secret), 8);
    }

    static byte[] random() {
        byte[] id = new byte[8];
        new SecureRandom().nextBytes(id);
        return id;
    }

    static void print(String name, String prefix, byte[] id) { System.out.println("  " + name + prefix + ":" + text(id)); }

    static String text(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i += 2) sb.append(i > 0 ? ":" : "").append(Integer.toHexString((b[i] & 0xff) << 8 | b[i + 1] & 0xff));
        return sb.toString();
    }
}

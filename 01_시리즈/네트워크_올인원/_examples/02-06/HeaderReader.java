import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.util.HexFormat;

/** 02-06: 02-04 실습에서 잡은 프레임 두 개(라우터 앞, 라우터 뒤)를 바이트로 읽고 체크섬을 계산해요. */
public class HeaderReader {

    static final String IP_REST = "ac1c0b0aac1c0c14";                          // 출발지 IP, 목적지 IP
    static final String TCP_AND_DATA =
            "e9d21f90ec032497767cd33c8018003f6fd600000101080a34b8fad288c8c99d"  // TCP 헤더 32바이트
          + "474554202f62696b65732f31323320485454502f312e310d0a486f73743a2031"  // 여기부터 HTTP
          + "37322e32382e31322e32303a383038300d0a557365722d4167656e743a206375"
          + "726c2f382e352e300d0a4163636570743a202a2f2a0d0a0d0a";
    static final String BEFORE = "00005e00530100005e0053100800" + "4500008d26e040004006a434" + IP_REST + TCP_AND_DATA;
    static final String AFTER  = "00005e00532000005e0053020800" + "4500008d26e040003f06a534" + IP_REST + TCP_AND_DATA;

    /** RFC 1071의 1의 보수 합: 16비트씩 더하고, 넘친 자리는 아래로 되돌려 더해요. */
    static int onesComplementSum(int start, ByteBuffer data) {
        long sum = start;
        ByteBuffer b = data.duplicate();
        while (b.remaining() >= 2) sum += b.getShort() & 0xffff;
        if (b.hasRemaining()) sum += (b.get() & 0xff) << 8;      // 홀수 길이면 뒤에 0이 있다고 봐요
        while (sum >> 16 != 0) sum = (sum & 0xffff) + (sum >> 16);
        return (int) sum;
    }

    static void read(String name, String hex) throws Exception {
        ByteBuffer frame = ByteBuffer.wrap(HexFormat.of().parseHex(hex));       // 기본이 네트워크 바이트 순서(빅 엔디언)
        System.out.println("[" + name + "] 프레임 " + frame.remaining() + "바이트");

        byte[] dst = new byte[6], src = new byte[6];
        frame.get(dst).get(src);
        int etherType = frame.getShort() & 0xffff;
        var mac = HexFormat.ofDelimiter(":");
        System.out.printf("  Ethernet %s -> %s, 다음 0x%04x%n", mac.formatHex(src), mac.formatHex(dst), etherType);

        ByteBuffer ip = frame.slice();
        int ihl = (ip.get(0) & 0x0f) * 4;                        // 아래 4비트 × 4바이트
        int total = ip.getShort(2) & 0xffff;
        boolean df = (ip.getShort(6) & 0x4000) != 0;             // 비트 하나만 떼어 봐요
        byte[] s = new byte[4], d = new byte[4];
        ip.get(12, s).get(16, d);
        System.out.printf("  IPv%d 헤더 %d, 전체 %d, DF %b, TTL %d, 다음 %d, %s -> %s%n", (ip.get(0) & 0xf0) >> 4, ihl, total, df,
                ip.get(8) & 0xff, ip.get(9), InetAddress.getByAddress(s).getHostAddress(), InetAddress.getByAddress(d).getHostAddress());
        System.out.printf("  IP 체크섬 0x%04x, 헤더 전체의 합 0x%04x (0xffff면 정상)%n",
                ip.getShort(10) & 0xffff, onesComplementSum(0, ip.slice(0, ihl)));

        ByteBuffer tcp = ip.slice(ihl, total - ihl);
        int dataOffset = ((tcp.get(12) & 0xf0) >> 4) * 4;
        int flags = tcp.get(13) & 0xff;
        System.out.printf("  TCP %d -> %d, 헤더 %d, 플래그 0x%02x (ACK %b, PSH %b, SYN %b), 데이터 %d%n",
                tcp.getShort(0) & 0xffff, tcp.getShort(2) & 0xffff, dataOffset, flags,
                (flags & 0x10) != 0, (flags & 0x08) != 0, (flags & 0x02) != 0, tcp.remaining() - dataOffset);

        // TCP 체크섬은 IP 주소까지 넣은 가상 헤더(pseudo-header)와 함께 계산해요
        ByteBuffer pseudo = ByteBuffer.allocate(12).put(s).put(d).put((byte) 0).put((byte) 6).putShort((short) tcp.remaining()).flip();
        int pseudoSum = onesComplementSum(0, pseudo);
        ByteBuffer zeroed = ByteBuffer.allocate(tcp.remaining()).put(tcp.duplicate()).flip().putShort(16, (short) 0);
        System.out.printf("  TCP 체크섬 칸 0x%04x, 가상 헤더만의 합 0x%04x, 제대로 계산하면 0x%04x%n",
                tcp.getShort(16) & 0xffff, pseudoSum, ~onesComplementSum(pseudoSum, zeroed) & 0xffff);
    }

    public static void main(String[] args) throws Exception {
        read("라우터 앞", BEFORE);
        read("라우터 뒤", AFTER);
        System.out.printf("IP 체크섬 계산: TTL 64면 0x%04x, 63이면 0x%04x%n", ipChecksum(64), ipChecksum(63));
        // 리틀 엔디언 컴퓨터가 순서를 바꾸지 않고 읽으면 생기는 일
        short port = ByteBuffer.wrap(new byte[]{0x1f, (byte) 0x90}).order(java.nio.ByteOrder.LITTLE_ENDIAN).getShort();
        System.out.printf("포트 1f 90: 빅 엔디언 %d, 리틀 엔디언 %d%n", 0x1f90, port & 0xffff);
    }

    static int ipChecksum(int ttl) {
        ByteBuffer h = ByteBuffer.wrap(HexFormat.of().parseHex("4500008d26e0400040060000" + IP_REST)).put(8, (byte) ttl);
        return ~onesComplementSum(0, h) & 0xffff;
    }
}

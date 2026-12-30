import java.util.HexFormat;

/** IPv4 헤더의 체크섬을 확인하고, 큰 패킷이 어떻게 나뉘는지 계산해요. */
public class FragmentPlan {
    public static void main(String[] args) {
        int data = args.length > 0 ? Integer.parseInt(args[0]) : 3008;   // IP 헤더를 뺀 데이터(ping -s 3000이면 3008)
        int mtu = args.length > 1 ? Integer.parseInt(args[1]) : 1500;
        int header = 20;
        int step = (mtu - header) / 8 * 8;                                // 마지막 조각만 빼고 8의 배수여야 해요
        if (step <= 0) throw new IllegalArgumentException("MTU가 너무 작아요: " + mtu);

        System.out.printf("데이터 %,d바이트, MTU %,d, 조각 하나에 최대 %,d바이트%n%n", data, mtu, step);
        System.out.println("조각   오프셋(바이트)  헤더에 적는 값   MF   데이터   패킷 길이");
        int count = 0, sent = 0;
        for (int offset = 0; offset < data; offset += step) {
            int size = Math.min(step, data - offset);
            boolean more = offset + size < data;
            System.out.printf("%3d %13d %14d %6d %8d %9d%n", ++count, offset, offset / 8, more ? 1 : 0, size, size + header);
            sent += size + header;
        }
        System.out.printf("%n조각 %d개, 보낸 바이트 %,d (나누지 않았다면 %,d)%n", count, sent, data + header);
        for (double loss : new double[]{0.001, 0.01, 0.05}) {
            System.out.printf("조각 하나가 사라질 확률 %.1f%% -> 전체를 잃을 확률 %.2f%%%n", loss * 100, (1 - Math.pow(1 - loss, count)) * 100);
        }

        // 02-06에서 읽은 헤더의 체크섬 확인: 모든 16비트를 더해 넘친 자리를 다시 더하면 ffff가 돼요
        byte[] h = HexFormat.of().parseHex("450000541c464000400100000a000a0a0a001428");
        int sum = sum(h);
        int checksum = ~sum & 0xffff;
        h[10] = (byte) (checksum >> 8);
        h[11] = (byte) checksum;
        System.out.printf("%n체크섬 계산: 합 %04x, 뒤집은 값 %04x, 넣고 다시 더하면 %04x%n", sum, checksum, sum(h));
        h[8]--;                                                          // 라우터가 TTL을 1 줄이면
        System.out.printf("TTL을 줄인 뒤 그대로 두면 합이 %04x -> ffff가 아니라 버려져요. 라우터가 다시 계산해야 해요%n", sum(h));
    }

    static int sum(byte[] header) {
        int sum = 0;
        for (int i = 0; i < header.length; i += 2) sum += (header[i] & 0xff) << 8 | header[i + 1] & 0xff;
        while (sum >> 16 != 0) sum = (sum & 0xffff) + (sum >> 16);
        return sum;
    }
}

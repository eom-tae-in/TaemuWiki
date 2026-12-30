import java.util.*;

/** 캡처한 TCP 헤더를 한 칸씩 풀고, 체크섬을 직접 계산해요. tcpdump -X에서 IP 헤더 20바이트를 포함해 복사하세요. */
public class TcpHeader {
    static final String SYN = "4500003cf37e40004006321e0a63000a0a63005085861f90956dc80000000000a002faf0023e0000020405b40402080ae17951b0000000000103030a";

    public static void main(String[] args) {
        byte[] p = HexFormat.of().parseHex((args.length > 0 ? String.join("", args) : SYN).replace(" ", ""));
        int ip = (p[0] & 15) * 4, len = u16(p, 2) - ip, header = (p[ip + 12] >> 4 & 15) * 4;
        System.out.printf("출발지 포트 %d, 목적지 포트 %d%n", u16(p, ip), u16(p, ip + 2));
        System.out.printf("순서 번호 %d, 확인 번호 %d%n", u32(p, ip + 4), u32(p, ip + 8));
        System.out.printf("헤더 길이 %d바이트(기본 20 + 옵션 %d), 데이터 %d바이트%n", header, header - 20, len - header);
        String[] names = {"FIN", "SYN", "RST", "PSH", "ACK", "URG", "ECE", "CWR"};
        var on = new ArrayList<String>();
        for (int i = 0; i < 8; i++) if ((p[ip + 13] >> i & 1) == 1) on.add(names[i]);
        System.out.printf("플래그 %s, 창 %d%n", on, u16(p, ip + 14));
        for (int i = ip + 20; i < ip + header; ) {
            int kind = p[i] & 255;
            if (kind == 0) break;
            if (kind == 1) { System.out.println("옵션 1  NOP (자리 채우기)"); i++; continue; }
            System.out.printf("옵션 %d  %s%n", kind, switch (kind) {
                case 2 -> "MSS " + u16(p, i + 2) + "바이트";
                case 3 -> "창 크기 배율 2^" + p[i + 2] + " = " + (1 << p[i + 2]) + "배";
                case 4 -> "SACK을 쓸 수 있어요";
                case 5 -> "SACK 구간 " + (p[i + 1] - 2) / 8 + "개";
                case 8 -> "시각 " + u32(p, i + 2) + ", 되돌려 주는 시각 " + u32(p, i + 6);
                default -> "길이 " + p[i + 1];
            });
            i += p[i + 1];
        }
        long sum = u16(p, 12) + u16(p, 14) + u16(p, 16) + u16(p, 18) + 6 + len;     // 가짜 헤더: 두 IP 주소, 프로토콜, 길이
        for (int i = 0; i < len; i += 2) if (i != 16) sum += (p[ip + i] & 255) << 8 | (i + 1 < len ? p[ip + i + 1] & 255 : 0);
        while (sum >> 16 != 0) sum = (sum & 0xffff) + (sum >> 16);
        System.out.printf("체크섬: 헤더에 적힌 값 %04x, 계산한 값 %04x%n", u16(p, ip + 16), ~sum & 0xffff);
    }

    static int u16(byte[] p, int i) { return (p[i] & 255) << 8 | p[i + 1] & 255; }
    static long u32(byte[] p, int i) { return (long) u16(p, i) << 16 | u16(p, i + 2); }
}

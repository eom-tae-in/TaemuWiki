import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 필요한 장비 수가 다른 서브넷들을 큰 것부터 차례로 잘라요(VLSM). */
public class Vlsm {
    record Need(String name, int hosts) {}

    public static void main(String[] args) {
        int start = parse("172.28.40.0"), end = start + 1024;       // 172.28.40.0/22
        List<Need> needs = new ArrayList<>(List.of(
                new Need("사무실 Wi-Fi", 200), new Need("서버", 60), new Need("프린터", 10),
                new Need("라우터 사이", 2), new Need("개발팀", 100)));
        int reserved = 2;                                            // 네트워크 주소와 브로드캐스트 주소. AWS라면 5
        needs.sort(Comparator.comparingInt(Need::hosts).reversed());
        int next = start;
        for (Need n : needs) {
            int bits = 32 - Integer.numberOfLeadingZeros(n.hosts + reserved - 1);
            int size = 1 << bits;
            next = (next + size - 1) & -size;                        // 블록은 자기 크기의 배수에서 시작해야 해요
            if (next + size > end) throw new IllegalStateException("자리가 모자라요: " + n.name);
            System.out.printf("%-10s 필요 %3d -> %s/%d (%d개, 남는 주소 %d)%n",
                    n.name, n.hosts, format(next), 32 - bits, size, size - reserved - n.hosts);
            next += size;
        }
        System.out.printf("다음 빈 자리: %s, 남은 주소 %d개%n", format(next), end - next);
    }

    static int parse(String ip) {
        int value = 0;
        for (String part : ip.split("\\.")) value = value << 8 | Integer.parseInt(part);
        return value;
    }

    static String format(int v) { return (v >>> 24) + "." + (v >>> 16 & 255) + "." + (v >>> 8 & 255) + "." + (v & 255); }
}

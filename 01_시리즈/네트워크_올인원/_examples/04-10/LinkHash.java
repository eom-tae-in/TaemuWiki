import java.util.Random;

/** 링크 네 개를 묶었을 때 흐름이 어떻게 나뉘는지 봐요. 실제 장비의 해시와는 다른 단순한 계산이에요. */
public class LinkHash {
    static final int LINKS = 4;

    public static void main(String[] args) {
        Random random = new Random(3);
        for (int flows : new int[]{1, 4, 8, 100, 10_000}) {
            int[] ports = new int[flows];
            for (int i = 0; i < flows; i++) ports[i] = 32768 + random.nextInt(28232);
            print("주소와 포트로 나눔", flows, ports, true);
        }
        System.out.println();
        int[] ports = new int[100];
        for (int i = 0; i < 100; i++) ports[i] = 32768 + random.nextInt(28232);
        print("주소만으로 나눔", 100, ports, false);
    }

    static void print(String how, int flows, int[] sourcePorts, boolean usePorts) {
        int[] load = new int[LINKS];
        for (int port : sourcePorts) load[pick(0xac1c0b0a, 0xac1c0c14, usePorts ? port : 0, usePorts ? 5432 : 0)]++;
        int busiest = 0;
        for (int n : load) busiest = Math.max(busiest, n);
        System.out.printf("%s, 흐름 %,6d개: %s  가장 바쁜 링크 %.0f%%%n",
                how, flows, java.util.Arrays.toString(load), 100.0 * busiest / flows);
    }

    static int pick(int srcIp, int dstIp, int srcPort, int dstPort) {
        int h = srcIp ^ dstIp ^ (srcPort << 16 | dstPort);
        h ^= h >>> 16;
        h ^= h >>> 8;
        return Math.floorMod(h, LINKS);
    }
}

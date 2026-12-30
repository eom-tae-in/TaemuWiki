/** 패킷 하나의 전송 지연과 전파 지연을 계산해요. JDK 25에서 실행했어요. */
public class DelayCalculator {
    static final double FIBER_KM_PER_MS = 299_792.458 / 1.468 / 1000;   // 광섬유 안의 빛: 1 ms에 약 204 km

    static void print(String name, double km, double mbps, int bytes) {
        double transmission = bytes * 8 / (mbps * 1000);                 // 비트 / (비트/ms)
        double propagation = km / FIBER_KM_PER_MS;
        System.out.printf("%-22s 전송 %9.5f ms, 전파 %8.4f ms, 이론상 최소 RTT %8.3f ms%n",
                name, transmission, propagation, 2 * propagation);
    }

    public static void main(String[] args) {
        print("집 안 20 m, 1 Gbps", 0.02, 1000, 1500);
        print("서울-부산 400 km, 1 Gbps", 400, 1000, 1500);
        print("서울-부산 400 km, 10 Mbps", 400, 10, 1500);
        print("태평양 10000 km, 1 Gbps", 10_000, 1000, 1500);
        print("태평양 10000 km, 100 Gbps", 10_000, 100_000, 1500);
    }
}

/** 07-08: NAT가 한 목적지로 열어 둘 수 있는 연결이 충분한지 계산해요. */
public class NatPorts {
    public static void main(String[] args) {
        int perIp = 55_000;                                    // AWS NAT Gateway: 공인 IP 하나가 같은 목적지로 열 수 있는 연결 수
        System.out.println("상황                          초당 새 연결  붙잡는 시간  동시에 필요한 포트  필요한 IP");
        print("매번 새 연결 (0.2초 + 뒷정리 60초)", 500, 60.2, perIp);
        print("매번 새 연결, 요청이 세 배",         1_500, 60.2, perIp);
        print("상대가 느려져 5초씩 걸림",           1_500, 65.0, perIp);
        System.out.printf("%-26s %10s %12s %,14d %10d%n", "커넥션 풀 (Pod 40개 x 50)", "-", "-", 40 * 50, ips(40 * 50, perIp));
    }
    static void print(String name, int perSecond, double seconds, int perIp) {
        double ports = perSecond * seconds;                    // 리틀의 법칙: 동시에 있는 수 = 들어오는 속도 x 머무는 시간
        System.out.printf("%-26s %,10d %10.1f초 %,14.0f %10d%n", name, perSecond, seconds, ports, ips(ports, perIp));
    }
    static int ips(double ports, int perIp) { return (int) Math.ceil(ports / perIp); }
}

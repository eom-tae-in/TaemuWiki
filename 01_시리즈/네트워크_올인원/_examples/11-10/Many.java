import java.net.InetAddress;

/** java Many.java <이름> <횟수>    저장하지 않고 같은 이름을 여러 번 찾아 걸린 시간을 재요 */
public class Many {
    public static void main(String[] args) throws Exception {
        java.security.Security.setProperty("networkaddress.cache.ttl", "0");
        int times = Integer.parseInt(args[1]);
        InetAddress.getByName(args[0]);
        long start = System.nanoTime();
        for (int i = 0; i < times; i++) InetAddress.getByName(args[0]);
        System.out.printf("한 번에 %.2fms%n", (System.nanoTime() - start) / 1e6 / times);
    }
}

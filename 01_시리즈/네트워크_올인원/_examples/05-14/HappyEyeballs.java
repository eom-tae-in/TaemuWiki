import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/** IPv6 길이 고장 났을 때, 하나씩 시도하는 방법과 Happy Eyeballs의 차이를 흉내 내요. 실제 연결은 하지 않아요. */
public class HappyEyeballs {
    record Address(String name, int connectMillis) {}                  // connectMillis가 음수면 답이 영원히 없어요

    static final int ATTEMPT_DELAY = 250;                              // RFC 8305의 권장 값
    static final int TIMEOUT = 3000;                                   // 하나씩 시도할 때 하나를 포기하는 시간

    public static void main(String[] args) throws Exception {
        run("둘 다 정상", List.of(new Address("IPv6", 30), new Address("IPv4", 35)));
        run("IPv6가 느림", List.of(new Address("IPv6", 400), new Address("IPv4", 35)));
        run("IPv6가 막힘", List.of(new Address("IPv6", -1), new Address("IPv4", 35)));
        System.out.println("\nNAT64: 192.0.2.10 -> " + nat64("192.0.2.10"));
    }

    static void run(String title, List<Address> addresses) throws Exception {
        long t = System.nanoTime();
        String one = sequential(addresses);
        long a = ms(t);
        t = System.nanoTime();
        String two = happy(addresses);
        System.out.printf("%-10s 하나씩: %s %,5dms   Happy Eyeballs: %s %,5dms%n", title, one, a, two, ms(t));
    }

    static CompletableFuture<String> connect(Address address) {
        CompletableFuture<String> f = new CompletableFuture<>();
        if (address.connectMillis >= 0)
            CompletableFuture.delayedExecutor(address.connectMillis, TimeUnit.MILLISECONDS).execute(() -> f.complete(address.name));
        return f;
    }

    static String sequential(List<Address> addresses) throws Exception {
        for (Address address : addresses) {
            try {
                return connect(address).get(TIMEOUT, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) { /* 다음 주소로 */ }
        }
        throw new IllegalStateException("모두 실패");
    }

    static String happy(List<Address> addresses) throws Exception {
        CompletableFuture<String> winner = new CompletableFuture<>();
        AtomicInteger next = new AtomicInteger();
        for (Address address : addresses) {
            if (next.getAndIncrement() > 0) {
                try {
                    return winner.get(ATTEMPT_DELAY, TimeUnit.MILLISECONDS);     // 250ms 안에 되면 다음은 시도하지 않아요
                } catch (TimeoutException e) { /* 앞의 시도를 살려 둔 채 다음도 시작 */ }
            }
            connect(address).thenAccept(winner::complete);             // 먼저 된 하나만 남아요
        }
        return winner.get(TIMEOUT, TimeUnit.MILLISECONDS);
    }

    static String nat64(String ipv4) {
        String[] p = ipv4.split("\\.");
        return "64:ff9b::%x:%x".formatted(Integer.parseInt(p[0]) << 8 | Integer.parseInt(p[1]), Integer.parseInt(p[2]) << 8 | Integer.parseInt(p[3]));
    }

    static long ms(long start) { return (System.nanoTime() - start) / 1_000_000; }
}

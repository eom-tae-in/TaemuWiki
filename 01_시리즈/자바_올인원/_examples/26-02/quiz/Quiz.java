import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Quiz {
    static final ThreadLocal<String> USER = new ThreadLocal<>();
    static final InheritableThreadLocal<String> TENANT = new InheritableThreadLocal<>();

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(1);
        pool.submit(() -> USER.set("kim")).get();
        String seen = pool.submit(() -> USER.get()).get();
        pool.submit(USER::remove).get();
        String after = pool.submit(() -> String.valueOf(USER.get())).get();
        System.out.println(seen + " " + after + " " + USER.get());

        String virt;
        try (ExecutorService v = Executors.newVirtualThreadPerTaskExecutor()) {
            v.submit(() -> USER.set("lee")).get();
            virt = v.submit(() -> String.valueOf(USER.get())).get();
        }
        System.out.println(virt);

        TENANT.set("main");
        ExecutorService pool2 = Executors.newFixedThreadPool(1);
        String first = pool2.submit(() -> TENANT.get()).get();
        TENANT.set("changed");
        String second = pool2.submit(() -> TENANT.get()).get();
        System.out.println(first + " " + second);
        pool.shutdown();
        pool2.shutdown();
    }
}

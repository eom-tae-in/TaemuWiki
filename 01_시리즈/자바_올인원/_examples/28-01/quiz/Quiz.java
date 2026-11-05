import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Quiz {
    public static void main(String[] args) throws Exception {
        try (HttpClient c = HttpClient.newHttpClient()) {
            var u = URI.create("http://localhost/").toURL().openConnection();
            System.out.println(c.connectTimeout().isPresent() + " " + u.getConnectTimeout() + " " + u.getReadTimeout());
        }

        ExecutorService pool = Executors.newSingleThreadExecutor();
        CountDownLatch started = new CountDownLatch(1);
        pool.submit(() -> {
            started.countDown();
            try { Thread.sleep(5_000); } catch (InterruptedException e) { System.out.print("interrupted "); }
        });
        pool.submit(() -> System.out.print("second "));
        started.await();
        List<Runnable> neverRan = pool.shutdownNow();
        System.out.println(neverRan.size() + " " + pool.awaitTermination(1, TimeUnit.SECONDS));

        Duration budget = Duration.ofSeconds(2);
        Duration perTry = budget.dividedBy(3);
        System.out.println(perTry.toMillis() + " " + perTry);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.println("hook")));
        System.out.println("main end");
    }
}

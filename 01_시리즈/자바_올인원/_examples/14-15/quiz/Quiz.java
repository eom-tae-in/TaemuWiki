import java.util.concurrent.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        Thread.Builder b = Thread.ofVirtual().name("worker-", 1);
        Thread t1 = b.unstarted(() -> {});
        Thread t2 = b.unstarted(() -> {});
        t1.setPriority(Thread.MIN_PRIORITY);

        String r;
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<Boolean> f = ex.submit(() -> Thread.currentThread().isVirtual());
            r = f.get() + " " + ex.isShutdown();
        }
        System.out.println(t1.getName() + " " + t2.getName() + " " + t1.getPriority() + " "
                + t1.isDaemon() + " " + t1.getState() + " " + r);
    }
}

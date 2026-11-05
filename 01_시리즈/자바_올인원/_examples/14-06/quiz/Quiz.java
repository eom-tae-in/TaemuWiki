import java.io.IOException;
import java.util.concurrent.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        String t1 = CompletableFuture.completedFuture(1).thenApply(x -> Thread.currentThread().getName()).join();

        CompletableFuture<Integer> f = new CompletableFuture<>();
        CompletableFuture<String> g = f.thenApply(x -> Thread.currentThread().getName());
        Thread th = new Thread(() -> f.complete(2), "completer");
        th.start(); th.join();

        CompletableFuture<Integer> e = CompletableFuture.<Integer>failedFuture(new IOException("x")).thenApply(x -> x + 1);
        String ex = e.handle((v, t) -> t.getClass().getSimpleName() + "/" + t.getCause().getClass().getSimpleName()).join();

        System.out.println(t1 + " " + g.join() + " " + ex);
    }
}

import java.util.*;
import java.util.concurrent.*;

public class Quiz {
    static long run(int webThreads, int dbThreads) throws Exception {
        ExecutorService web = Executors.newFixedThreadPool(webThreads);
        ExecutorService db = Executors.newFixedThreadPool(dbThreads);
        long t = System.nanoTime();
        List<Future<Integer>> fs = new ArrayList<>();
        for (int i = 0; i < 16; i++)                                              // 요청 16개, 각자 DB 호출 200 ms
            fs.add(web.submit(() -> db.submit(() -> { Thread.sleep(200); return 1; }).get()));
        for (Future<Integer> f : fs) f.get();
        long rounds = Math.round((System.nanoTime() - t) / 200e6);               // 200 ms가 몇 번 지났나
        web.shutdown(); db.shutdown();
        return rounds;
    }
    public static void main(String[] args) throws Exception {
        System.out.println(run(8, 2) + " " + run(16, 2) + " " + run(8, 8));
    }
}

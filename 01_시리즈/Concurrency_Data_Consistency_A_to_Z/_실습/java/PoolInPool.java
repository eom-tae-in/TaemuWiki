import java.util.concurrent.*;

/** 풀 안의 작업이 같은 풀에 일을 맡기고 기다리면, 일할 사람이 남지 않아요. */
public class PoolInPool {
    // #region rent
    static String rent(ExecutorService own, ExecutorService helper,
                       CyclicBarrier both) throws Exception {
        both.await(1, TimeUnit.SECONDS);                        // 기록
        Future<String> price = helper.submit(() -> "1,500원");   // 요금 계산을 맡기고
        return "대여 " + price.get(1, TimeUnit.SECONDS);         // 여기서 기다려요
    }
    // #endregion
    static void run(String name, ExecutorService own, ExecutorService helper) throws Exception {
        var both = new CyclicBarrier(2);
        var a = own.submit(() -> rent(own, helper, both));
        var b = own.submit(() -> rent(own, helper, both));
        String result;
        try { result = a.get(3, TimeUnit.SECONDS) + ", " + b.get(3, TimeUnit.SECONDS); }
        catch (ExecutionException e) { result = "1초를 기다려도 요금 계산이 시작되지 못함 (" + e.getCause().getClass().getSimpleName() + ")"; }
        System.out.println(name + ": " + result);
        own.shutdownNow(); helper.shutdownNow();
    }
    public static void main(String[] args) throws Exception {
        var one = Executors.newFixedThreadPool(2);
        run("같은 풀(2명)에 맡김", one, one);
        run("다른 풀에 맡김     ", Executors.newFixedThreadPool(2), Executors.newFixedThreadPool(2));
    }
}

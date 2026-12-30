import java.util.concurrent.*;
import java.util.stream.*;

/** 기다리는 일(300ms) 열두 개를 "비동기"로 감싸요. 누가 대신 기다리는지에 따라 걸리는 시간이 달라요 */
class Wrap {
    static void slowCall() { try { Thread.sleep(300); } catch (InterruptedException e) { } }
    static void time(String name, Executor who) {
        long t = System.nanoTime();
        var all = IntStream.range(0, 12).mapToObj(i -> who == null ? CompletableFuture.runAsync(Wrap::slowCall) : CompletableFuture.runAsync(Wrap::slowCall, who)).toList();
        long back = (System.nanoTime() - t) / 1_000_000; all.forEach(CompletableFuture::join);
        System.out.printf("%-26s 부르는 데 %dms, 다 끝나는 데 %,dms%n", name, back, (System.nanoTime() - t) / 1_000_000);
    }
    public static void main(String[] args) {
        System.out.println("CPU " + Runtime.getRuntime().availableProcessors() + "개, 함께 쓰는 풀의 스레드 " + ForkJoinPool.commonPool().getParallelism() + "개");
        time("함께 쓰는 풀(기본값)", null);
        time("스레드 12개짜리 풀", Executors.newFixedThreadPool(12));
        time("가상 스레드", Executors.newVirtualThreadPerTaskExecutor());
        System.exit(0);
    }
}

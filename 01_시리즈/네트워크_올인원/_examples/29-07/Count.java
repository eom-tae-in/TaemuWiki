import java.util.concurrent.atomic.*;

/** 여러 스레드가 숫자를 0.7초 동안 올려요. 숫자 하나를 함께 쓰는 것과 저마다 세었다가 합치는 것을 견줘요.   java Count.java */
class Count {
    static volatile boolean end;

    static double run(int threads, Runnable up, java.util.function.LongSupplier sum) throws Exception {
        end = false; var all = new Thread[threads]; long before = sum.getAsLong(), t = System.nanoTime();
        for (int k = 0; k < threads; k++) (all[k] = new Thread(() -> { while (!end) for (int j = 0; j < 1000; j++) up.run(); })).start();
        Thread.sleep(700); end = true; for (var x : all) x.join();
        return (sum.getAsLong() - before) / ((System.nanoTime() - t) / 1e9) / 1e6;
    }

    public static void main(String[] a) throws Exception {
        var one = new AtomicLong(); var each = new LongAdder();
        run(2, one::incrementAndGet, one::get); run(2, each::increment, each::sum);                                        // 몸풀기
        for (int n : new int[] {1, 2, 4})
            System.out.printf("스레드 %d개: 숫자 하나를 함께 %.0f백만 번, 저마다 세기 %.0f백만 번 (1초에)%n", n, run(n, one::incrementAndGet, one::get), run(n, each::increment, each::sum));
    }
}

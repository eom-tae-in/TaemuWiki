import java.util.concurrent.TimeUnit;

/** 다른 스레드가 바꾼 값을 언제까지나 못 볼 수 있어요. */
public class Visible {
    static boolean plainStop; static volatile boolean volatileStop;

    static String watch(Thread reader, Runnable stop) throws InterruptedException {
        reader.setDaemon(true); reader.start();
        Thread.sleep(300);                                        // 읽는 쪽이 충분히 돌아 최적화되게
        stop.run();
        reader.join(1_500);
        return reader.isAlive() ? "1.5초가 지나도 못 봄" : "바로 멈춤";
    }

    public static void main(String[] args) throws Exception {
        long[] spins = new long[2];
        System.out.println("평범한 필드  " + watch(new Thread(() -> { while (!plainStop) spins[0]++; }), () -> plainStop = true));
        System.out.println("volatile     " + watch(new Thread(() -> { while (!volatileStop) spins[1]++; }), () -> volatileStop = true));
        System.exit(0);
    }
}

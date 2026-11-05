import java.util.concurrent.locks.LockSupport;

/**
 * 01-08 실습 2 — 스레드 두 개가 공을 주고받으면 한 번에 얼마나 걸릴까?
 * 한 스레드가 상대를 깨우고(unpark) 자기는 잠들기(park)를 반복해요.
 * 매번 OS가 잠든 스레드를 깨워 CPU에 올려야 해서, 컨텍스트 스위칭 비용이 대략 드러나요.
 * 실행: java PingPong.java
 */
public class PingPong {
    static volatile int turn = 0;          // 0이면 ping 차례, 1이면 pong 차례
    static final int ROUNDS = 200_000;

    public static void main(String[] args) throws Exception {
        Thread[] t = new Thread[2];
        t[0] = new Thread(() -> play(0, t), "ping");
        t[1] = new Thread(() -> play(1, t), "pong");
        long start = System.nanoTime();
        t[0].start(); t[1].start();
        t[0].join(); t[1].join();
        long ns = System.nanoTime() - start;
        System.out.printf("공을 %,d번 주고받는 데 %,d ms%n", ROUNDS * 2, ns / 1_000_000);
        System.out.printf("한 번 넘길 때마다(깨우기 + 스케줄링) 약 %.1f µs%n", ns / 1000.0 / (ROUNDS * 2));
    }

    static void play(int me, Thread[] t) {
        Thread other = null;
        for (int i = 0; i < ROUNDS; i++) {
            while (turn != me) LockSupport.park();   // 내 차례가 올 때까지 잠들기
            turn = 1 - me;                            // 공을 넘기고
            if (other == null) other = t[1 - me];
            LockSupport.unpark(other);                // 상대를 깨워요
        }
    }
}

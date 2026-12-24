/** 28-06 예측해 보기 확인: volatile 없는 깃발 반복문 안에 System.out.print("")를 넣으면? */
public class Predict {
    static boolean stopA, stopB;                       // 둘 다 volatile이 아님

    public static void main(String[] args) throws Exception {
        Thread a = new Thread(() -> { long n = 0; while (!stopA) n++; });
        Thread b = new Thread(() -> { while (!stopB) System.out.print(""); });
        a.setDaemon(true); b.setDaemon(true);
        a.start(); b.start();
        Thread.sleep(500);                             // JIT이 반복문을 컴파일할 시간
        stopA = true; stopB = true;
        a.join(1000); b.join(1000);                    // 1초까지만 기다림
        System.out.println("그냥 반복 멈춤? " + !a.isAlive() + " / print(\"\") 넣은 반복 멈춤? " + !b.isAlive());
    }
}

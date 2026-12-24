/** 다른 스레드가 바꾼 값을 끝내 보지 못하는 반복문이에요. */
public class StopFlag {
    static boolean plainStop;
    static volatile boolean volatileStop;

    // #region loops
    static void plainLoop()    { long n = 0; while (!plainStop) n++; }
    static void volatileLoop() { long n = 0; while (!volatileStop) n++; }
    // #endregion

    static String run(String name, Runnable loop, Runnable stop) throws Exception {
        var worker = new Thread(loop, name);
        worker.setDaemon(true);              // 끝나지 않아도 프로그램은 종료돼요
        worker.start();
        Thread.sleep(500);                   // 반복문이 충분히 돌아 최적화되게
        stop.run();                          // main이 "그만"이라고 써요
        worker.join(3_000);                  // 최대 3초 기다려요
        return worker.isAlive() ? "3초가 지나도 계속 돌아요" : "멈췄어요";
    }

    public static void main(String[] args) throws Exception {
        System.out.println("보통 변수: " + run("plain", StopFlag::plainLoop, () -> plainStop = true));
        System.out.println("volatile:  " + run("volatile", StopFlag::volatileLoop, () -> volatileStop = true));
        System.out.println("main이 다시 읽은 값: plainStop=" + plainStop);
    }
}

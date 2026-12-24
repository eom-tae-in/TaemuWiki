import java.util.*;
import java.util.concurrent.*;

/** 서로 다른 자전거 네 대를 네 명이 빌려요. 자물쇠를 몇 개로 나누느냐에 따라 걸리는 시간이 달라요. */
public class LockScope {
    static final Object ALL = new Object();
    static class Bike { boolean free = true; }

    // #region scope
    static void takeWithOneLock(Bike bike) throws Exception {
        synchronized (ALL) { work(bike); }       // 모든 자전거가 자물쇠 하나
    }
    static void takeWithBikeLock(Bike bike) throws Exception {
        synchronized (bike) { work(bike); }      // 자전거마다 자물쇠 하나
    }
    // #endregion
    static void work(Bike bike) throws Exception { Thread.sleep(100); bike.free = false; }

    interface Take { void run(Bike b) throws Exception; }
    static long millis(Take take) throws Exception {
        long t = System.nanoTime();
        try (var pool = Executors.newFixedThreadPool(4)) {
            var all = new ArrayList<Future<?>>();
            for (int i = 0; i < 4; i++) all.add(pool.submit(() -> { take.run(new Bike()); return null; }));
            for (var f : all) f.get(5, TimeUnit.SECONDS);
        }
        return Math.round((System.nanoTime() - t) / 1e8) * 100;
    }
    public static void main(String[] args) throws Exception {
        System.out.println("자전거 4대, 락 안에서 하는 일 100ms");
        System.out.println("자물쇠 하나로 모두:   약 " + millis(LockScope::takeWithOneLock) + "ms");
        System.out.println("자전거마다 자물쇠:    약 " + millis(LockScope::takeWithBikeLock) + "ms");
    }
}

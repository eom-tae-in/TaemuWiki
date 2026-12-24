package moduta;

import java.util.concurrent.*;

/** 락을 잡고 1초 동안 일하는 프로세스. renew면 다른 스레드가 150밀리초마다 기한을 미뤄요. */
class Holder {
    public static void main(String[] args) throws Exception {
        try (var x = new RedisLock(); var timer = Executors.newSingleThreadScheduledExecutor()) {
            String me = args[0]; long ttl = 500; boolean renew = args[1].equals("renew"); var lost = new java.util.concurrent.atomic.AtomicBoolean();
            if (!x.take("lock:J1", me, ttl)) { System.out.println("못 잡음"); return; }
            System.out.println("잡음");
            // #region watch
            if (renew) timer.scheduleAtFixedRate(() -> {
                if (!x.renew("lock:J1", me, ttl)) lost.set(true);
            }, 150, 150, TimeUnit.MILLISECONDS);
            // #endregion
            Thread.sleep(1000);                                  // 일
            Thread.sleep(200);
            System.out.println("끝 " + (lost.get() ? "락을 잃은 걸 뒤늦게 앎" : "잃었다는 신호 없음") + ", 놓기 " + (x.free("lock:J1", me) ? "성공" : "실패"));
        }
        System.exit(0);
    }
}

package moduta;

import java.util.concurrent.*;

/** 서버가 1초 멈췄어요. 답을 받아야 다음을 보내는 시험은 이 멈춤을 거의 못 봐요. */
class HiddenStall {
    static class Server { final long stop = System.nanoTime() + 1_000_000_000L; synchronized void serve() throws InterruptedException { long now = System.nanoTime(); if (now > stop && now < stop + 1_000_000_000L) TimeUnit.NANOSECONDS.sleep(stop + 1_000_000_000L - now); Thread.sleep(5); } }
    public static void main(String[] args) throws Exception {
        // #region closed
        var closed = new Times();
        var server = new Server();
        for (int i = 0; i < 400; i++) {                  // 손님 한 명이 이어서
            long start = System.nanoTime();
            server.serve();
            closed.add(System.nanoTime() - start);
        }
        // #endregion
        // #region open
        var open = new Times();
        var other = new Server();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            long begin = System.nanoTime();
            for (int i = 0; i < 400; i++) {              // 10ms마다 새 손님
                long due = begin + i * 10_000_000L;
                TimeUnit.NANOSECONDS.sleep(due - System.nanoTime());
                pool.submit(() -> {
                    other.serve();
                    open.add(System.nanoTime() - due);   // 오려던 때부터
                    return null;
                });
            }
        }
        // #endregion
        for (var t : new Object[][]{{"답을 받고 다음을 보냄", closed}, {"정해진 때마다 보냄", open}}) { var x = (Times) t[1]; System.out.printf("%s: 평균 %.0f, p50 %.0f, p95 %.0f, p99 %.0f, 최대 %.0fms, 100ms 넘은 것 %d/%d건%n", t[0], x.average(), x.ms(50), x.ms(95), x.ms(99), x.ms(100), x.all.stream().filter(n -> n > 100_000_000L).count(), x.all.size()); }
    }
}

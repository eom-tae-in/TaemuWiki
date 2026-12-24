package ch46;

import bike.reward.*;
import lab.*;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 밀린 400건을 언제 다 따라잡을까요? 새 반납도 1초에 60건씩 계속 와요. 작업자를 1명, 2명, 4명으로 바꿔 봐요. */
public class CatchUp {
    static final int BEHIND = 400, COMING = 60;
    public static void main(String[] args) throws Exception {
        double one = 0;
        for (int workers : new int[]{1, 2, 4}) {
            try (var lab = Lab.redis(); var db = Night.fresh("rd46c", 10, 10); var app = Night.service(lab.port, db); var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                var stream = app.getBean(RewardStream.class); stream.open("A"); var n = new AtomicInteger(); var made = new AtomicInteger(); var stop = new AtomicBoolean();
                for (int i = 0; i < 200; i++) stream.tell(ride(made)); while (slow(stream, "w0") > 0) { }                         // 몸풀기
                if (one == 0) { for (int i = 0; i < 200; i++) stream.tell(ride(made)); long t = System.nanoTime(); for (int i = 0; i < 200; i++) slow(stream, "w0"); one = 200 / ((System.nanoTime() - t) / 1e9); say("작업자 한 명은 1초에 %.0f건, 새로 오는 것은 1초에 %d건, 밀린 것은 %d건", one, COMING, BEHIND); }
                made.set(0);
                for (int i = 0; i < BEHIND; i++) stream.tell(ride(made));
                long start = System.nanoTime();
                pool.submit(() -> { for (int i = 0; !stop.get(); i++) { while (System.nanoTime() < start + i * 1_000_000_000L / COMING) Thread.sleep(1); stream.tell(ride(made)); } return null; });
                for (int w = 0; w < workers; w++) { String me = "w" + w; pool.submit(() -> { while (!stop.get()) n.addAndGet(slow(stream, me)); return null; }); }
                while (made.get() - n.get() > 5) Thread.sleep(5);
                double took = (System.nanoTime() - start) / 1e9, guess = BEHIND / (one * workers - COMING); stop.set(true);
                say("작업자 %d명   계산: %d ÷ (%.0f - %d) = %4.1f초   실제: %4.1f초", workers, BEHIND, one * workers, COMING, guess, took);
            }
        }
    }
    static RewardLedger.Ride ride(AtomicInteger made) { return new RewardLedger.Ride("A", "N" + made.incrementAndGet(), "U" + made.get() % 50); }
    /** 한 건에 10ms가 걸리는 일. 바깥 회사에 묻는 시간을 흉내 냈어요. */
    static int slow(RewardStream stream, String me) {
        long due = System.nanoTime() + 10_000_000; int k = stream.work("A", me, 1);
        if (k > 0) for (long left; (left = due - System.nanoTime()) > 0; ) java.util.concurrent.locks.LockSupport.parkNanos(left);
        return k;
    }
}

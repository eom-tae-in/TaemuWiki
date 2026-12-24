import java.util.*;
import java.util.concurrent.*;

/** 자전거가 없으면 반납을 기다려요. 깨어난 뒤 다시 확인하지 않으면 없는 자전거를 가져가요. */
public class WaitForBike {
    // #region station
    static class Station {
        private int bikes = 0;
        private int waiting = 0;                          // 기록
        synchronized int waiting() { return waiting; }    // 기록

        synchronized void giveBack() { bikes++; notifyAll(); }

        synchronized int takeWithIf() throws InterruptedException {
            waiting++;                                    // 기록
            if (bikes == 0) wait();         // 깨어나면 있다고 믿어요
            return --bikes;
        }
        synchronized int takeWithWhile() throws InterruptedException {
            waiting++;                                    // 기록
            while (bikes == 0) wait();      // 깨어나면 다시 봐요
            return --bikes;
        }
        // #endregion
        synchronized int bikes() { return bikes; }
        synchronized Optional<Integer> takeWithin(long millis) throws InterruptedException {
            // #region deadline
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
            while (bikes == 0) {
                long left = deadline - System.nanoTime();
                if (left <= 0) return Optional.empty();         // 시간이 다 됐어요
                TimeUnit.NANOSECONDS.timedWait(this, left);     // 남은 만큼만 기다려요
            }
            return Optional.of(--bikes);
            // #endregion
        }
    }

    static String run(boolean recheck) throws Exception {
        var station = new Station();
        var got = Collections.synchronizedList(new ArrayList<String>());
        var threads = new ArrayList<Thread>();
        for (String who : List.of("A", "B")) {
            var t = new Thread(() -> {
                try { int left = recheck ? station.takeWithWhile() : station.takeWithIf(); got.add(who); }
                catch (InterruptedException e) { /* 그만 기다려요 */ }
            }, who);
            t.start(); threads.add(t);
        }
        while (station.waiting() < 2 || threads.stream().anyMatch(t -> t.getState() != Thread.State.WAITING)) Thread.sleep(5);
        station.giveBack();                                     // 한 대만 반납
        for (var t : threads) t.join(300);
        String out = "가져간 사람 " + got.size() + "명, 남은 자전거 " + station.bikes() + "대, 아직 기다리는 사람 "
                + threads.stream().filter(Thread::isAlive).count() + "명";
        threads.forEach(Thread::interrupt);
        for (var t : threads) t.join();
        return out;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("if로 확인:    " + run(false));
        System.out.println("while로 확인: " + run(true));
        long t = System.nanoTime();
        System.out.println("300ms 한도:   " + new Station().takeWithin(300) + ", 걸린 시간 약 " + Math.round((System.nanoTime() - t) / 1e8) * 100 + "ms");
    }
}

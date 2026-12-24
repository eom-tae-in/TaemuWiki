package moduta;

import static moduta.Db.must;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.springframework.scheduling.concurrent.*;
import org.springframework.scheduling.support.CronTrigger;

/** 매초 울리는 예약인데 일이 2.5초 걸리면? 스프링의 두 스케줄러를 견줘요. */
class SlowTick {
    public static void main(String[] args) throws Exception {
        var one = new ThreadPoolTaskScheduler(); one.setPoolSize(1); one.initialize();
        count("스레드 하나짜리 스케줄러", one, one::shutdown);
        var pool = new ThreadPoolTaskScheduler(); pool.setPoolSize(8); pool.initialize();
        count("스레드 여덟짜리 스케줄러", pool, pool::shutdown);
        var virtual = new SimpleAsyncTaskScheduler(); virtual.setVirtualThreads(true);
        count("가상 스레드 스케줄러", virtual, virtual::close);
    }
    static void count(String name, org.springframework.scheduling.TaskScheduler s, Runnable stop) throws Exception {
        while (System.currentTimeMillis() % 1000 > 100) Thread.sleep(10);
        Thread.sleep(300);
        var started = new AtomicInteger(); var now = new AtomicInteger(); var most = new AtomicInteger();
        s.schedule(() -> { started.incrementAndGet(); most.accumulateAndGet(now.incrementAndGet(), Math::max); try { Thread.sleep(2500); } catch (InterruptedException e) { return; } now.decrementAndGet(); }, new CronTrigger("* * * * * *"));
        Thread.sleep(9000); System.out.printf("%s: 정시 9번 가운데 시작 %d번, 한꺼번에 도는 일 최대 %d개%n", name, started.get(), most.get()); stop.run();
        must(started.get() >= 2, "돌아야 해요");
    }
}

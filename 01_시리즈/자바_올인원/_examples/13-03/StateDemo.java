import java.io.*;
import java.lang.management.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.*;

/**
 * 13-03 스레드 생명주기와 6가지 상태 실습 ①~⑥
 */
public class StateDemo {
    static final Object lock = new Object();

    public static void main(String[] args) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) eachState();
        if (only.isEmpty() || only.contains("2")) timeline();
        if (only.isEmpty() || only.contains("3")) waitNotify();
        if (only.isEmpty() || only.contains("4")) threadDump();
        if (only.isEmpty() || only.contains("5")) interrupts();
        if (only.isEmpty() || only.contains("6")) runnableButIdle();
    }

    static Thread.State settle(Thread t) throws InterruptedException { Thread.sleep(100); return t.getState(); }

    // ① 상황별 getState()
    static void eachState() throws Exception {
        Map<String, Thread.State> r = new LinkedHashMap<>();
        Thread t = new Thread(() -> { });
        r.put("new Thread(..) 직후", t.getState());
        t.start(); t.join();
        r.put("run()이 끝난 뒤", t.getState());

        Thread busy = new Thread(() -> { long x = 0; while (!Thread.currentThread().isInterrupted()) x++; });
        busy.start(); r.put("계산 중(바쁜 반복)", settle(busy)); busy.interrupt(); busy.join();

        Thread sleeper = new Thread(() -> { try { Thread.sleep(10_000); } catch (InterruptedException e) { } });
        sleeper.start(); r.put("Thread.sleep(10초)", settle(sleeper)); sleeper.interrupt(); sleeper.join();

        Thread waiter = new Thread(() -> { synchronized (lock) { try { lock.wait(); } catch (InterruptedException e) { } } });
        waiter.start(); r.put("lock.wait()", settle(waiter)); waiter.interrupt(); waiter.join();

        Thread timedWaiter = new Thread(() -> { synchronized (lock) { try { lock.wait(10_000); } catch (InterruptedException e) { } } });
        timedWaiter.start(); r.put("lock.wait(10초)", settle(timedWaiter)); timedWaiter.interrupt(); timedWaiter.join();

        Thread joiner = new Thread(() -> { try { sleeper.join(); Thread.currentThread().join(); } catch (InterruptedException e) { } });
        joiner.start(); r.put("다른 스레드.join()", settle(joiner)); joiner.interrupt(); joiner.join();

        Thread parker = new Thread(LockSupport::park);
        parker.start(); r.put("LockSupport.park()", settle(parker)); LockSupport.unpark(parker); parker.join();

        Thread blocked;
        synchronized (lock) {                                                  // main이 lock을 쥐고 있음
            blocked = new Thread(() -> { synchronized (lock) { } });
            blocked.start(); r.put("synchronized 입구에서 대기", settle(blocked));
        }
        blocked.join();

        ReentrantLock rl = new ReentrantLock();
        rl.lock();
        Thread rlWaiter = new Thread(() -> { rl.lock(); rl.unlock(); });
        rlWaiter.start(); r.put("ReentrantLock.lock() 대기", settle(rlWaiter));
        rl.unlock(); rlWaiter.join();

        try (ServerSocket ss = new ServerSocket(0); Socket c = new Socket("127.0.0.1", ss.getLocalPort()); Socket peer = ss.accept()) {
            Thread reader = new Thread(() -> { try { c.getInputStream().read(); } catch (IOException e) { } });
            reader.start(); r.put("소켓 read()에서 데이터 대기", settle(reader));
            c.close(); reader.join();
        }

        Thread vt = Thread.ofVirtual().start(() -> { try { Thread.sleep(10_000); } catch (InterruptedException e) { } });
        r.put("가상 스레드 sleep(10초)", settle(vt)); vt.interrupt(); vt.join();

        System.out.println("① 상황별 getState()");
        r.forEach((k, v) -> System.out.printf("   %-26s → %s%n", k, v));
    }

    // ② 한 스레드의 일생을 1 ms마다 관찰
    static void timeline() throws Exception {
        ReentrantLock rl = new ReentrantLock();
        Thread t = new Thread(() -> {
            long x = 0; long end = System.nanoTime() + 50_000_000; while (System.nanoTime() < end) x++;       // 50 ms 계산
            try { Thread.sleep(100); } catch (InterruptedException e) { }                                   // 100 ms 잠
            synchronized (lock) { }                                                                         // main이 쥔 lock 기다림
            synchronized (lock) { try { lock.wait(); } catch (InterruptedException e) { } }               // notify까지 기다림
            rl.lock(); rl.unlock();                                                                         // ReentrantLock 기다림
        }, "worker");
        List<String> seq = new ArrayList<>();
        Thread.State prev = null;
        long since = System.nanoTime(), t0 = since;
        boolean holding = false, notified = false, rlHeld = false;
        synchronized (lock) { }                                                    // 데우기
        seq.add("NEW");
        prev = Thread.State.NEW;
        long start = System.nanoTime();
        t.start();
        // 각본: 100 ms에 lock을 150 ms 쥠 → 80 ms 뒤 ReentrantLock을 쥐고 notify, lock을 40 ms 더 쥠 → 80 ms 뒤 ReentrantLock 놓음
        Thread director = new Thread(() -> {
            try {
                Thread.sleep(100);
                synchronized (lock) { Thread.sleep(150); }
                Thread.sleep(80);
                rl.lock();
                synchronized (lock) { lock.notifyAll(); Thread.sleep(40); }       // notify 후 40 ms 더 쥐고 있음
                Thread.sleep(80);
                rl.unlock();
            } catch (InterruptedException e) { }
        });
        director.start();
        while (true) {
            Thread.State s = t.getState();
            long now = System.nanoTime();
            if (s != prev) {
                seq.set(seq.size() - 1, seq.get(seq.size() - 1) + String.format("(%d ms)", (now - since) / 1_000_000));
                seq.add(s.name());
                prev = s; since = now;
            }
            if (s == Thread.State.TERMINATED) break;
            Thread.sleep(0, 200_000);
        }
        director.join();
        System.out.println("② 50 ms 계산 → sleep(100) → synchronized 대기 → wait() → ReentrantLock 대기 → 끝, 1 ms 간격 관찰:");
        System.out.println("   " + String.join(" → ", seq));
    }

    // ③ notify 받은 뒤 바로 RUNNABLE이 아니에요
    static void waitNotify() throws Exception {
        Thread w = new Thread(() -> { synchronized (lock) { try { lock.wait(); } catch (InterruptedException e) { } } });
        w.start(); Thread.sleep(100);
        Thread.State before = w.getState(), afterNotify;
        synchronized (lock) {
            lock.notify();
            Thread.sleep(100);
            afterNotify = w.getState();                                        // main이 아직 lock을 쥐고 있음
        }
        w.join();
        System.out.println("③ wait() 중 " + before + " → notify() 했지만 main이 lock을 아직 쥐고 있으면 " + afterNotify + " → lock을 놓자 끝남(" + w.getState() + ")");
    }

    // ④ 스레드 덤프에서 상태 읽기
    static void threadDump() throws Exception {
        Object a = new Object();
        Thread owner = new Thread(() -> { synchronized (a) { try { Thread.sleep(5_000); } catch (InterruptedException e) { } } }, "owner");
        owner.start(); Thread.sleep(50);
        Thread blocked = new Thread(() -> { synchronized (a) { } }, "blocked-one");
        Thread waiting = new Thread(() -> { synchronized (lock) { try { lock.wait(); } catch (InterruptedException e) { } } }, "waiting-one");
        ReentrantLock rl = new ReentrantLock(); rl.lock();
        Thread parked = new Thread(() -> { rl.lock(); rl.unlock(); }, "parked-one");
        blocked.start(); waiting.start(); parked.start();
        Thread.sleep(200);
        long pid = ProcessHandle.current().pid();
        Process p = new ProcessBuilder("jcmd", String.valueOf(pid), "Thread.print").redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes()).lines().toList();
        p.waitFor();
        System.out.println("④ jcmd " + pid + " Thread.print 발췌:");
        for (String name : new String[]{"owner", "blocked-one", "waiting-one", "parked-one"}) {
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith("\"" + name + "\"")) {
                    System.out.println("   \"" + name + "\"");
                    for (int j = i + 1; j < Math.min(lines.size(), i + 12) && !lines.get(j).isBlank(); j++) {
                        String l = lines.get(j).trim();
                        if (l.startsWith("java.lang.Thread.State") || l.startsWith("- ")) System.out.println("      " + l.replaceAll("0x[0-9a-f]+", "0x…"));
                    }
                }
            }
        }
        owner.interrupt(); waiting.interrupt(); rl.unlock();
        owner.join(); blocked.join(); waiting.join(); parked.join();
    }

    // ⑤ 인터럽트로 깨울 수 있는 상태, 없는 상태
    static void interrupts() throws Exception {
        Thread s = new Thread(() -> { try { Thread.sleep(10_000); } catch (InterruptedException e) { System.out.print(""); } });
        s.start(); Thread.sleep(100);
        long t = System.nanoTime(); s.interrupt(); s.join();
        double sleepMs = (System.nanoTime() - t) / 1e6;
        Thread b;
        Thread.State afterInterrupt;
        synchronized (lock) {
            b = new Thread(() -> { synchronized (lock) { } });
            b.start(); Thread.sleep(100);
            b.interrupt(); Thread.sleep(100);
            afterInterrupt = b.getState();
        }
        b.join();
        System.out.printf("⑤ TIMED_WAITING(sleep)에 interrupt() → %.2f ms 만에 끝남 · BLOCKED(synchronized 대기)에 interrupt() → 0.1초 뒤에도 %s (락을 얻을 때까지)%n", sleepMs, afterInterrupt);
    }

    // ⑥ RUNNABLE인데 CPU를 안 쓰는 경우
    static void runnableButIdle() throws Exception {
        ThreadMXBean tm = ManagementFactory.getThreadMXBean();
        try (ServerSocket ss = new ServerSocket(0); Socket c = new Socket("127.0.0.1", ss.getLocalPort()); Socket peer = ss.accept()) {
            Thread reader = new Thread(() -> { try { c.getInputStream().read(); } catch (IOException e) { } });
            Thread busy = new Thread(() -> { long x = 0; while (!Thread.currentThread().isInterrupted()) x++; });
            reader.start(); busy.start();
            Thread.sleep(50);
            long r0 = tm.getThreadCpuTime(reader.threadId()), b0 = tm.getThreadCpuTime(busy.threadId());
            Thread.sleep(500);
            long r1 = tm.getThreadCpuTime(reader.threadId()), b1 = tm.getThreadCpuTime(busy.threadId());
            System.out.printf("⑥ 0.5초 동안: 소켓 read 대기 스레드 %s · CPU %.1f ms / 계산 스레드 %s · CPU %.1f ms%n",
                    reader.getState(), (r1 - r0) / 1e6, busy.getState(), (b1 - b0) / 1e6);
            busy.interrupt(); c.close(); reader.join(); busy.join();
        }
    }
}

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 손님 2,000명이 한꺼번에 끊긴 뒤 다시 붙는 모습.  java Storm.java 방법
 *  서버는 손님을 들일 때 DB를 20ms 써요. DB 연결이 4개라 1초에 200명까지 들여요. 끊긴 지 2초 뒤에 살아나요. */
class Storm {
    static final int GUESTS = 2000, DB = 4, WORK = 20, GIVE_UP = 1000;
    static final AtomicIntegerArray arrive = new AtomicIntegerArray(200), enter = new AtomicIntegerArray(200);
    static long start; static int second() { return (int) Math.min(199, (System.currentTimeMillis() - start) / 1000); }

    static long rest(String how, int tries) {             // tries번 잇달아 실패한 뒤 쉴 시간(ms)
        long grow = Math.min(30_000, 1000L << Math.min(tries, 5));
        return switch (how) {
            case "1초마다" -> 1000;
            case "두_배씩", "두_배씩_거절도" -> grow;
            case "두_배씩_섞어서", "섞고_거절도" -> ThreadLocalRandom.current().nextLong(grow);
            default -> throw new IllegalArgumentException(how);
        };
    }

    public static void main(String[] a) throws Exception {
        start = System.currentTimeMillis();
        var db = new Semaphore(DB, true); var wasted = new AtomicInteger();
        Thread.startVirtualThread(() -> { try {
            Thread.sleep(2000);                            // 서버가 다시 켜지는 시간
            var door = new ServerSocket(9000, 10_000);
            while (true) { Socket s; try { s = door.accept(); } catch (IOException e) { Thread.sleep(100); continue; }
              Thread.startVirtualThread(() -> { try (s) {
                arrive.incrementAndGet(second());
                if (a[0].endsWith("거절도") && db.getQueueLength() > 100) return;   // 1초 안에 못 들일 손님은 바로 돌려보내요
                db.acquire(); try { Thread.sleep(WORK); } finally { db.release(); }
                s.getOutputStream().write('y'); Thread.sleep(5);
                if (s.getInputStream().read() != 'k') wasted.incrementAndGet();   // 손님이 이미 떠났어요
            } catch (Exception e) { wasted.incrementAndGet(); } }); }
        } catch (Exception e) { e.printStackTrace(); } });

        var left = new CountDownLatch(GUESTS); var asked = new AtomicInteger();
        for (int i = 0; i < GUESTS; i++) Thread.startVirtualThread(() -> {
            for (int tries = 0; ; tries++) {
                try { Thread.sleep(rest(a[0], tries)); } catch (InterruptedException e) { return; }
                try (var s = new Socket()) {
                    asked.incrementAndGet();
                    s.connect(new InetSocketAddress("localhost", 9000), GIVE_UP); s.setSoTimeout(GIVE_UP);
                    if (s.getInputStream().read() == 'y') { s.getOutputStream().write('k'); enter.incrementAndGet(second()); left.countDown(); return; }
                } catch (IOException e) { }
            }
        });
        boolean all = left.await(40, TimeUnit.SECONDS); int last = second(), peak = 0;
        for (int i = 0; i < 200; i++) peak = Math.max(peak, arrive.get(i));
        System.out.printf("%s: %s, 시도 %,d번, 가장 몰린 1초 %,d건, 헛일 %,d건%n", a[0],
            all ? last + "초에 모두 들어옴" : "40초가 지나도 %,d명 남음".formatted(left.getCount()), asked.get(), peak, wasted.get());
        var line = new StringBuilder("  1초마다 온 수 "); for (int i = 2; i <= Math.min(last, 21); i++) line.append(arrive.get(i)).append(' ');
        line.append("\n  들어온 사람  "); for (int t : new int[]{5, 10, 20, 40}) { int n = 0; for (int i = 0; i < t; i++) n += enter.get(i); line.append("%d초 %,d명  ".formatted(t, n)); }
        System.out.println(line); Runtime.getRuntime().halt(0);
    }
}

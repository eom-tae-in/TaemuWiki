import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 만드는 쪽이 쓰는 쪽보다 두 배 빠를 때, 가운데 줄을 어떻게 두느냐로 무엇이 달라지는지 봐요.   java Pipe.java pile|wait|drop
    만드는 쪽은 1초에 1,000개까지 만들 수 있고, 쓰는 쪽은 하나에 2밀리초 걸려요. 하나는 10KB예요 */
class Pipe {
    record Item(long born, byte[] body) { }

    public static void main(String[] a) throws Exception {
        String how = a[0]; int sec = 5; var line = new LinkedBlockingQueue<Item>(how.equals("pile") ? Integer.MAX_VALUE : 100);
        var made = new AtomicInteger(); var used = new AtomicInteger(); var gone = new AtomicInteger(); var oldest = new AtomicLong(); long end = System.nanoTime() + sec * 1_000_000_000L;
        Thread.ofPlatform().daemon().start(() -> { try { while (true) { var x = line.take(); long t = System.nanoTime(); while (System.nanoTime() - t < 2_000_000) Thread.onSpinWait(); used.incrementAndGet(); oldest.set((System.nanoTime() - x.born) / 1_000_000); } } catch (InterruptedException e) { } });
        long next = System.nanoTime();
        while (System.nanoTime() < end) {
            var x = new Item(System.nanoTime(), new byte[10_000]);
            if (how.equals("drop")) { if (!line.offer(x)) gone.incrementAndGet(); } else line.put(x);         // 줄이 차면 put은 기다리고, offer는 바로 포기해요
            made.incrementAndGet(); next = Math.max(next + 1_000_000, System.nanoTime()); while (System.nanoTime() < next) Thread.onSpinWait();
        }
        System.out.printf("%s: 1초에 만든 것 %d개, 쓴 것 %d개, 버린 것 %d개 | 줄에 %d개(%.1fMB), 방금 쓴 것의 나이 %dms%n",
                switch (how) { case "pile" -> "쌓아 두기"; case "wait" -> "멈추게 하기"; default -> "버리기"; }, made.get() / sec, used.get() / sec, gone.get() / sec, line.size(), line.size() / 100.0, oldest.get());
        System.exit(0);
    }
}

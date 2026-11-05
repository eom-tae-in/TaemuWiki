package demo;

import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.logging.*;
import java.util.logging.Formatter;

// 동기 파일 핸들러 vs 큐에 넣고 다른 스레드가 쓰는 비동기 핸들러 — 빠르지만, 죽으면?
public class AsyncDemo {
    static class AsyncHandler extends Handler {
        final Handler target; final BlockingQueue<LogRecord> q = new ArrayBlockingQueue<>(100_000);
        AsyncHandler(Handler target) {
            this.target = target;
            Thread t = new Thread(() -> { try { while (true) target.publish(q.take()); } catch (InterruptedException e) { } }, "log-writer");
            t.setDaemon(true);
            t.start();
        }
        @Override public void publish(LogRecord r) { q.offer(r); }       // 큐가 가득 차면 버림 (Logback neverBlock과 비슷)
        @Override public void flush() { target.flush(); }
        @Override public void close() { }
    }

    public static void main(String[] a) throws Exception {
        String mode = a[0];
        Path file = Path.of(a[1]);
        Formatter f = new Formatter() { @Override public String format(LogRecord r) { return r.getSequenceNumber() + " " + r.getMessage() + "\n"; } };
        StreamHandler fileH = new StreamHandler(new BufferedOutputStream(Files.newOutputStream(file), 8192), f) {
            @Override public synchronized void publish(LogRecord r) { super.publish(r); flush(); }   // 건마다 flush (동기식 기본값처럼)
        };
        Handler h = mode.equals("sync") ? fileH : new AsyncHandler(fileH);
        Logger log = Logger.getLogger("orders");
        log.setUseParentHandlers(false);
        log.addHandler(h);
        int n = 50_000;
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) log.info("주문 " + i);
        long ns = (System.nanoTime() - t) / n;
        System.out.printf("%-5s 호출 쪽 %,d ns/건%n", mode, ns);
        System.out.flush();
        Runtime.getRuntime().halt(0);                                       // 정리 없이 즉사(크래시·SIGKILL 흉내)
    }
}

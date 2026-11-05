import java.lang.management.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ThreadMXBean mx = ManagementFactory.getThreadMXBean();
        Object lock = new Object();
        Thread t;
        String r;
        synchronized (lock) {
            t = new Thread(() -> { synchronized (lock) { } }, "worker");
            t.start();
            Thread.sleep(100);
            ThreadInfo ti = mx.getThreadInfo(t.threadId());
            r = ti.getThreadState() + " " + ti.getLockOwnerName() + " " + ti.getLockName().startsWith("java.lang.Object@");
        }
        t.join();
        System.out.println(r + " " + (mx.findDeadlockedThreads() == null) + " " + t.getState());
    }
}

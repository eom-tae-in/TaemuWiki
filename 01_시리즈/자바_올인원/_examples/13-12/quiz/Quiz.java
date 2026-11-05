import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ReentrantLock a = new ReentrantLock(), b = new ReentrantLock();
        Thread t = new Thread(() -> {
            b.lock();
            try {
                a.lock();                    // main이 a를 쥐고 있어서 기다림
                try { } finally { a.unlock(); }
            } finally { b.unlock(); }
        });
        a.lock();
        t.start();
        Thread.sleep(100);
        System.out.print(b.tryLock() + " ");
        System.out.print(b.tryLock(100, TimeUnit.MILLISECONDS) + " ");
        System.out.print(t.getState() + " ");
        a.unlock();
        t.join();
        System.out.println(b.tryLock());
    }
}

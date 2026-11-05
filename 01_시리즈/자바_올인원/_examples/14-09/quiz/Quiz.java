import java.util.concurrent.locks.AbstractQueuedSynchronizer;

public class Quiz {
    static final class Gate extends AbstractQueuedSynchronizer {
        Gate(int n) { setState(n); }
        @Override protected int tryAcquireShared(int x) {
            for (;;) {
                int s = getState(), r = s - x;
                if (r < 0 || compareAndSetState(s, r)) return r;
            }
        }
        @Override protected boolean tryReleaseShared(int x) {
            for (;;) {
                int s = getState();
                if (compareAndSetState(s, s + x)) return true;
            }
        }
        int permits() { return getState(); }
    }

    public static void main(String[] args) throws Exception {
        Gate g = new Gate(2);
        boolean a = g.tryAcquireSharedNanos(1, 0);
        boolean b = g.tryAcquireSharedNanos(2, 0);
        g.releaseShared(3);
        boolean c = g.tryAcquireSharedNanos(4, 0);
        System.out.println(a + " " + b + " " + c + " " + g.permits() + " " + g.hasQueuedThreads());
    }
}

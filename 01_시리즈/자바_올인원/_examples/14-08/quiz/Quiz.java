import java.util.concurrent.locks.StampedLock;

public class Quiz {
    public static void main(String[] args) {
        StampedLock sl = new StampedLock();
        long s1 = sl.tryOptimisticRead();
        boolean v1 = sl.validate(s1);
        long w = sl.writeLock();
        boolean v2 = sl.validate(s1);
        long s0 = sl.tryOptimisticRead();          // 쓰기 락이 잡혀 있는 동안
        sl.unlockWrite(w);
        long s2 = sl.tryOptimisticRead();
        long r = sl.readLock();
        boolean v3 = sl.validate(s2);
        sl.unlockRead(r);
        System.out.println(v1 + " " + v2 + " " + (s0 == 0) + " " + v3 + " " + sl.validate(s1));
    }
}

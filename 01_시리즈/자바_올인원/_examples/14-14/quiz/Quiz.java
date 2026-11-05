import java.util.concurrent.*;

public class Quiz {
    static final class Count extends RecursiveTask<Integer> {
        final int lo, hi;
        Count(int lo, int hi) { this.lo = lo; this.hi = hi; }
        @Override protected Integer compute() {
            if (hi - lo <= 3) return 1;                 // 잎 작업 하나
            int mid = (lo + hi) >>> 1;
            Count left = new Count(lo, mid), right = new Count(mid, hi);
            left.fork();
            int r = right.compute();
            return left.join() + r;
        }
    }

    public static void main(String[] args) {
        ForkJoinPool pool = new ForkJoinPool(3);
        Count c = new Count(0, 20);
        int leaves = pool.invoke(c);

        ForkJoinTask<Integer> f = pool.submit(new RecursiveTask<Integer>() {
            @Override protected Integer compute() { return 1 / (leaves - 8); }
        });
        f.quietlyJoin();

        System.out.println(leaves + " " + c.isDone() + " " + pool.getParallelism() + " "
                + f.isCompletedAbnormally() + " " + f.getException().getClass().getSimpleName());
        pool.close();
    }
}

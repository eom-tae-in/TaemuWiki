import java.util.concurrent.*;

public class Quiz {
    public static void main(String[] args) throws InterruptedException {
        ArrayBlockingQueue<Integer> q = new ArrayBlockingQueue<>(2);
        boolean a = q.offer(1);
        q.add(2);
        boolean b = q.offer(3);
        String c;
        try { q.add(4); c = "ok"; } catch (IllegalStateException e) { c = "ISE"; }
        Integer d = q.poll();
        Integer e = q.peek();
        boolean f = q.offer(5, 10, TimeUnit.MILLISECONDS);
        System.out.println(a + " " + b + " " + c + " " + d + " " + e + " " + f + " " + q + " " + q.remainingCapacity());
    }
}

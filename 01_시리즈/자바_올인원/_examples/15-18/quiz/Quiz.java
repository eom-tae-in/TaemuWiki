import java.lang.invoke.*;

public class Quiz {
    static class Counter { volatile int n; }

    static final VarHandle N;
    static {
        try { N = MethodHandles.lookup().findVarHandle(Counter.class, "n", int.class); }
        catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
    }

    public static void main(String[] args) {
        Counter c = new Counter();
        boolean a = N.compareAndSet(c, 0, 10);
        boolean b = N.compareAndSet(c, 0, 20);
        int old = (int) N.getAndAdd(c, 5);
        int witness = (int) N.compareAndExchange(c, 15, 1);
        System.out.println(a + " " + b + " " + old + " " + witness + " " + c.n);
    }
}

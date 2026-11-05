import java.lang.invoke.*;
import java.util.function.Supplier;

public class Quiz {
    static Supplier<String> f() { return () -> "x"; }
    static Supplier<String> g(String s) { return () -> s; }

    public static void main(String[] args) throws Throwable {
        MethodHandle max = MethodHandles.lookup().findStatic(Math.class, "max",
                MethodType.methodType(int.class, int.class, int.class));
        int r = (int) max.invokeExact(3, 5);
        String w;
        try { long bad = (long) max.invokeExact(3, 5); w = "ok" + bad; } catch (WrongMethodTypeException e) { w = "WMTE"; }
        Object boxed = max.invoke(Integer.valueOf(7), 2);
        System.out.println((f() == f()) + " " + (g("a") == g("a")) + " " + f().getClass().isHidden() + " "
                + r + " " + w + " " + boxed);
    }
}

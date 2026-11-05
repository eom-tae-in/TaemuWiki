import java.lang.invoke.*;
import java.lang.reflect.*;

public class Quiz {
    static int half(int x) {
        if (x % 2 != 0) throw new IllegalArgumentException("홀수");
        return x / 2;
    }

    public static void main(String[] args) throws Throwable {
        MethodHandle h = MethodHandles.lookup().findStatic(Quiz.class, "half", MethodType.methodType(int.class, int.class));
        Method m = Quiz.class.getDeclaredMethod("half", int.class);
        System.out.println((int) h.invokeExact(10) + " " + h.invoke(8) + " " + m.invoke(null, 6));
        String[] names = { "invoke", "reflect", "exact" };
        for (int i = 0; i < 3; i++) {
            try {
                Object r = switch (i) {
                    case 0 -> h.invoke(3);
                    case 1 -> m.invoke(null, 3);
                    default -> h.invokeExact(3);
                };
                System.out.println(names[i] + " " + r);
            } catch (Throwable t) {
                System.out.println(names[i] + " " + t.getClass().getSimpleName());
            }
        }
    }
}

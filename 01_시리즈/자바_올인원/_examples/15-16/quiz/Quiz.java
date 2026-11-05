import java.lang.reflect.*;

public class Quiz {
    static native int twice(int x);          // 라이브러리는 올리지 않았어요

    public static void main(String[] args) throws Exception {
        Method m = Quiz.class.getDeclaredMethod("twice", int.class);
        System.out.print(Modifier.isNative(m.getModifiers()) + " ");
        System.out.print(Modifier.isNative(Object.class.getMethod("hashCode").getModifiers()) + " ");
        try {
            System.out.println(twice(21));
        } catch (UnsatisfiedLinkError e) {
            System.out.println(e.getMessage());
        }
    }
}

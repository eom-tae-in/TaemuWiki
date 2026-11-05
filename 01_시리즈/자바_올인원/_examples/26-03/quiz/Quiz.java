import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Proxy;

/** 26-03 퀴즈 2: 출력 예측 — 프록시 · 애너테이션 보존 · 클래스 초기화. */
public class Quiz {
    interface Greeter { String outer(); String inner(); }

    static class Impl implements Greeter {
        public String outer() { return "o" + this.inner(); }
        public String inner() { return "i"; }
    }

    @Retention(RetentionPolicy.CLASS) @interface Kept { }
    @Retention(RetentionPolicy.RUNTIME) @interface Seen { }
    @Kept @Seen static class Target { }

    static int inits;
    static class Lazy { static { inits++; } }

    public static void main(String[] args) throws Exception {
        int[] calls = {0};
        Impl impl = new Impl();
        Greeter g = (Greeter) Proxy.newProxyInstance(Quiz.class.getClassLoader(), new Class<?>[] {Greeter.class},
                (p, m, a) -> { calls[0]++; return m.invoke(impl, a); });
        String r = g.outer();
        System.out.println(r + " " + calls[0] + " " + (g instanceof Impl));

        System.out.println(Target.class.isAnnotationPresent(Kept.class) + " " + Target.class.isAnnotationPresent(Seen.class)
                + " " + Proxy.isProxyClass(Target.class.getAnnotation(Seen.class).getClass()));

        Class.forName("Quiz$Lazy", false, Quiz.class.getClassLoader());
        int before = inits;
        Class.forName("Quiz$Lazy");
        System.out.println(before + " " + inits);
    }
}

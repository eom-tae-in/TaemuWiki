import java.lang.reflect.Constructor;

public class Quiz {
    static final StringBuilder log = new StringBuilder();

    static class Counter {
        static final Counter INSTANCE = new Counter();
        static int a;
        static int b = 0;

        Counter() {
            a++;
            b++;
        }
    }

    static class Lazy {
        static { log.append("L"); }

        static void hello() { log.append("h"); }

        static class Holder {
            static { log.append("H"); }
            static final Lazy INSTANCE = new Lazy();
        }

        static Lazy get() { return Holder.INSTANCE; }
    }

    enum Single { INSTANCE }

    public static void main(String[] args) throws Exception {
        System.out.println(Counter.a + " " + Counter.b);

        Lazy.hello();
        log.append("-");
        Lazy.get();
        Lazy.get();
        System.out.println(log);

        Constructor<?> c = Single.class.getDeclaredConstructors()[0];
        c.setAccessible(true);
        try {
            c.newInstance("X", 1);
            System.out.println("made");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }
}

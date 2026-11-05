import java.lang.reflect.*;
import java.util.*;

public class Quiz {
    interface Greeter { String greet(String n); String twice(String n); }
    static class Impl implements Greeter {
        public String greet(String n) { return "hi " + n; }
        public String twice(String n) { return greet(n) + "/" + greet(n); }
    }

    public static void main(String[] args) {
        List<String> calls = new ArrayList<>();
        Greeter target = new Impl();
        Greeter g = (Greeter) Proxy.newProxyInstance(Greeter.class.getClassLoader(), new Class<?>[] { Greeter.class },
                (proxy, m, a) -> { calls.add(m.getName()); return m.invoke(target, a); });
        System.out.println(g.twice("kim"));
        System.out.println(calls);
        System.out.println(g.equals(g) + " " + calls.size());
    }
}

import java.lang.reflect.*;
import java.util.*;

public class Quiz {
    interface Repo {
        String name();
        List<String> all();
        int count();
        default String hello() { return "hi " + name(); }
    }

    public static void main(String[] args) {
        List<String> calls = new ArrayList<>();
        InvocationHandler h = (proxy, m, a) -> { calls.add(m.getName()); return null; };   // 무엇이든 null을 돌려주는 "목"
        Repo r = (Repo) Proxy.newProxyInstance(Repo.class.getClassLoader(), new Class<?>[] { Repo.class }, h);

        System.out.println(r.name() + " " + r.all() + " " + r.hello());
        try {
            System.out.println(r.count());
        } catch (RuntimeException e) {
            System.out.println(e.getClass().getSimpleName());
        }
        System.out.println(calls);
    }
}

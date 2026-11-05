import java.lang.reflect.*;
import java.util.*;

/** 17-08 닫힌 세계 분석용 예제 앱 — 정적으로 보이는 호출, 상수 이름의 리플렉션, 변수 이름의 리플렉션, 프록시, 리소스, 람다를 섞음 */
public class NativeApp {
    interface Greeter { String greet(String who); }
    static class Hello implements Greeter { public String greet(String who) { return "hello " + who; } }
    static class Rare implements Greeter { public String greet(String who) { return "rare " + who; } }        // 코드에 new가 있지만 거의 안 감
    static class Unused implements Greeter { public String greet(String who) { return "unused"; } }          // 어디서도 안 씀
    public static class PluginA { public PluginA() { } public String name() { return "A"; } }                 // 상수 이름으로 찾음
    public static class PluginB { public PluginB() { } public String name() { return "B"; } }                 // 변수 이름으로 찾음

    public static void main(String[] args) throws Exception {
        Greeter g = args.length > 5 ? new Rare() : new Hello();
        System.out.println(g.greet("world"));
        List<Integer> xs = new ArrayList<>(List.of(3, 1, 2));
        xs.sort(Comparator.naturalOrder());
        System.out.println(xs.stream().map(x -> x * 10).toList());
        Object a = Class.forName("NativeApp$PluginA").getDeclaredConstructor().newInstance();                 // 상수 → 분석기가 알 수 있음
        String which = args.length > 0 ? args[0] : "B";
        Object b = Class.forName("NativeApp$Plugin" + which).getDeclaredConstructor().newInstance();        // 변수 → 알 수 없음
        System.out.println(a.getClass().getMethod("name").invoke(a) + "" + b.getClass().getMethod("name").invoke(b));
        Greeter p = (Greeter) Proxy.newProxyInstance(NativeApp.class.getClassLoader(), new Class<?>[] { Greeter.class }, (o, m, ar) -> "proxy " + ar[0]);
        System.out.println(p.greet("x"));
        System.out.println(NativeApp.class.getResource("/NativeApp.class") != null);
    }
}

import java.lang.reflect.*;

/**
 * 19-05 동적 프록시의 두 가지 함정
 *   ① 예외 포장: 처리기가 m.invoke의 InvocationTargetException을 풀지 않으면 호출자는 UndeclaredThrowableException을 받음
 *   ② 생성자를 건너뛴 프록시(스프링이 Objenesis로 하는 방식) + final 메서드 = 필드가 null
 *   javac -d out ProxyTraps.java && java -Dstdout.encoding=UTF-8 -cp out ProxyTraps
 */
public class ProxyTraps {
    interface Svc { String run(String s); String io() throws java.io.IOException; }
    static class Impl implements Svc {
        public String run(String s) { throw new IllegalStateException("재고 없음"); }
        public String io() throws java.io.IOException { throw new java.io.IOException("디스크"); }
    }

    // ② 주입된 필드를 쓰는 서비스와, 스프링 CGLIB 프록시 흉내(위임형 하위 클래스)
    static class Repo { String name() { return "주문 저장소"; } }
    static class OrderService {
        Repo repo;                                            // 스프링이라면 @Autowired로 채워질 자리
        OrderService() { repo = new Repo(); System.out.println("   [OrderService 생성자 실행]"); }
        public String find() { return "find → " + repo.name(); }
        public final String findFinal() { return "findFinal → " + repo.name(); }   // final: 하위 클래스가 못 덮음
    }
    static class OrderService$$Proxy extends OrderService {   // 원래는 실행 중에 생성
        static OrderService target;                           // 진짜 빈
        @Override public String find() { System.out.println("   (가로챔: find)"); return target.find(); }
    }

    public static void main(String[] a) throws Exception {
        System.out.println("① 예외 포장");
        Impl t = new Impl();
        Svc naive = (Svc) Proxy.newProxyInstance(Svc.class.getClassLoader(), new Class<?>[] { Svc.class }, (p, m, x) -> m.invoke(t, x));
        Svc good = (Svc) Proxy.newProxyInstance(Svc.class.getClassLoader(), new Class<?>[] { Svc.class }, (p, m, x) -> {
            try { return m.invoke(t, x); } catch (InvocationTargetException e) { throw e.getCause(); }   // 포장을 벗겨 그대로 던짐
        });
        Svc bad = (Svc) Proxy.newProxyInstance(Svc.class.getClassLoader(), new Class<?>[] { Svc.class }, (p, m, x) -> { throw new Exception("처리기의 검사 예외"); });
        show("naive.run()", () -> naive.run("x"));
        show("good.run() ", () -> good.run("x"));
        show("naive.io() ", () -> naive.io());
        show("good.io()  ", () -> good.io());
        show("bad.run()  ", () -> bad.run("x"));

        System.out.println("\n② 생성자를 건너뛴 프록시 + final 메서드");
        System.out.println("   진짜 빈 만들기:");
        OrderService$$Proxy.target = new OrderService();
        System.out.println("   프록시를 생성자 없이 만들기(ReflectionFactory — Objenesis가 HotSpot에서 쓰는 방식):");
        @SuppressWarnings("unchecked")
        Constructor<OrderService$$Proxy> noInit = (Constructor<OrderService$$Proxy>) sun.reflect.ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(OrderService$$Proxy.class, Object.class.getDeclaredConstructor());
        OrderService proxy = noInit.newInstance();
        System.out.println("   (생성자 출력 없음) proxy.repo = " + proxy.repo);
        show("proxy.find()     ", () -> proxy.find());
        show("proxy.findFinal()", () -> proxy.findFinal());
    }

    interface Call { Object call() throws Exception; }
    static void show(String n, Call c) {
        try { System.out.println("   " + n + " → 값 " + c.call()); }
        catch (Throwable e) {
            StringBuilder sb = new StringBuilder(e.getClass().getSimpleName());
            for (Throwable k = e.getCause(); k != null; k = k.getCause()) sb.append(" ← ").append(k.getClass().getSimpleName());
            Throwable root = e; while (root.getCause() != null) root = root.getCause();
            System.out.println("   " + n + " → " + sb + (root.getMessage() != null ? " (" + root.getMessage().replaceAll("\"", "'") + ")" : ""));
        }
    }
}

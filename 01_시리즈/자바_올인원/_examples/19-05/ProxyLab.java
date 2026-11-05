import java.lang.annotation.*;
import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.lang.reflect.*;
import java.util.*;

/**
 * 19-05 동적 프록시 — ① JDK Proxy로 인터페이스 호출 가로채기, ② self-invocation 함정(@Tx가 안 걸림),
 * ③ 클래스 기반 프록시(CGLIB·ByteBuddy 방식)를 ClassFile API로 직접 만들기 — 위임형 vs 상속형, final 메서드,
 * ④ 프록시 클래스 캐시, ⑤ 호출 비용.
 *   javac -d out ProxyLab.java && java -Dstdout.encoding=UTF-8 -cp out ProxyLab
 */
public class ProxyLab {
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) @interface Tx {}

    public interface OrderApi { String place(String item); String audit(String item); default String hello() { return "안녕"; } }
    public static class OrderService implements OrderApi {
        public OrderService() { log("OrderService 생성자 실행"); }
        @Tx public String place(String item) { log("place 본문"); return "주문(" + item + ")+" + audit(item); }   // 같은 객체의 다른 @Tx 메서드 호출
        @Tx public String audit(String item) { log("audit 본문"); return "감사"; }
        public final String id() { log("id 본문(final)"); return "svc-1"; }
    }
    static final List<String> LOG = new ArrayList<>();
    static void log(String s) { if (!LOG_OFF) LOG.add(s); }

    // 트랜잭션 흉내를 내는 처리기 — @Tx가 붙은 메서드면 앞뒤로 기록
    static final class TxHandler implements InvocationHandler {
        final Object target;
        TxHandler(Object target) { this.target = target; }
        @Override public Object invoke(Object proxy, Method m, Object[] args) throws Throwable {
            if (m.isDefault()) return InvocationHandler.invokeDefault(proxy, m, args);
            Method impl = target.getClass().getMethod(m.getName(), m.getParameterTypes());
            boolean tx = impl.isAnnotationPresent(Tx.class);
            if (tx && !LOG_OFF) LOG.add("[TX 시작 " + m.getName() + "]");
            try { return m.invoke(target, args); }
            finally { if (tx && !LOG_OFF) LOG.add("[TX 커밋 " + m.getName() + "]"); }
        }
    }

    // ③에서 생성한 서브클래스가 부르는 가로채기 지점
    public static final class Hooks {
        public static Object target;                       // 위임형이 부를 진짜 대상
        public static void before(String name) { if (!LOG_OFF) LOG.add("[TX 시작 " + name + "]"); }
        public static void after(String name) { if (!LOG_OFF) LOG.add("[TX 커밋 " + name + "]"); }
    }

    public static void main(String[] a) throws Throwable {
        System.out.println("① JDK 동적 프록시 — 인터페이스를 구현한 클래스를 실행 중에 만듦");
        OrderService target = new OrderService();
        LOG.clear();
        OrderApi proxy = (OrderApi) Proxy.newProxyInstance(OrderApi.class.getClassLoader(), new Class<?>[] { OrderApi.class }, new TxHandler(target));
        Class<?> pc = proxy.getClass();
        System.out.println("   클래스 " + pc.getName() + " · 상위 " + pc.getSuperclass().getSimpleName() + " · 인터페이스 " + Arrays.stream(pc.getInterfaces()).map(Class::getSimpleName).toList()
                + " · final? " + Modifier.isFinal(pc.getModifiers()) + " · 모듈 " + pc.getModule().getName());
        System.out.println("   메서드 " + Arrays.stream(pc.getDeclaredMethods()).map(Method::getName).sorted().toList());
        System.out.println("   필드 " + Arrays.stream(pc.getDeclaredFields()).map(f -> f.getName() + ":" + f.getType().getSimpleName()).sorted().toList());
        System.out.println("   proxy instanceof OrderApi " + (proxy instanceof OrderApi) + " · instanceof OrderService " + ((Object) proxy instanceof OrderService));
        try { OrderService s = (OrderService) (Object) proxy; } catch (ClassCastException e) { System.out.println("   (OrderService) proxy → ClassCastException"); }
        System.out.println("   default 메서드 hello() → " + proxy.hello() + " (InvocationHandler.invokeDefault)");

        System.out.println("\n② self-invocation — proxy.place()가 안에서 this.audit()를 부르면");
        LOG.clear();
        String r = proxy.place("책");
        System.out.println("   결과 " + r);
        System.out.println("   기록 " + LOG);
        LOG.clear();
        proxy.audit("책");
        System.out.println("   비교: proxy.audit() 직접 → " + LOG);

        System.out.println("\n③ 클래스 기반 프록시 — OrderService를 상속하는 클래스를 실행 중에 만들기 (CGLIB·ByteBuddy 방식)");
        for (boolean delegate : new boolean[] { true, false }) {
            Class<?> sub = makeSubclass(delegate);
            LOG.clear();
            Hooks.target = delegate ? target : null;
            OrderService p = (OrderService) sub.getConstructor().newInstance();
            List<String> ctor = new ArrayList<>(LOG);
            LOG.clear();
            String res = p.place("펜");
            System.out.printf("   %s %s%n     생성할 때 %s%n     p.place() → %s%n     기록 %s%n", delegate ? "[위임형 — 스프링 방식]" : "[상속형 — super 호출]", sub.getName(), ctor, res, LOG);
            LOG.clear();
            p.id();
            System.out.println("     final id() → 기록 " + LOG + " (가로채지 못함)");
            System.out.println("     instanceof OrderService " + (p instanceof OrderService) + " · 상위 클래스 " + sub.getSuperclass().getSimpleName());
        }

        System.out.println("\n④ 프록시 클래스는 캐시돼요");
        Object p1 = Proxy.newProxyInstance(OrderApi.class.getClassLoader(), new Class<?>[] { OrderApi.class }, (x, m, args) -> null);
        Object p2 = Proxy.newProxyInstance(OrderApi.class.getClassLoader(), new Class<?>[] { OrderApi.class }, (x, m, args) -> null);
        Object p3 = Proxy.newProxyInstance(OrderApi.class.getClassLoader(), new Class<?>[] { OrderApi.class, Runnable.class }, (x, m, args) -> null);
        Object p4 = Proxy.newProxyInstance(OrderApi.class.getClassLoader(), new Class<?>[] { Runnable.class, OrderApi.class }, (x, m, args) -> null);
        System.out.println("   같은 인터페이스 → 같은 클래스 " + (p1.getClass() == p2.getClass()) + " (" + p1.getClass().getSimpleName() + ") · 순서만 다른 두 인터페이스 → 같은 클래스? " + (p3.getClass() == p4.getClass())
                + " (" + p3.getClass().getSimpleName() + ", " + p4.getClass().getSimpleName() + ")");
        System.out.println("   Object의 메서드도 처리기로 감 — 처리기가 늘 null을 주면: toString() → " + p1 + " · hashCode() → " + tryHash(p1));

        System.out.println("\n⑤ 호출 비용 (1천만 번씩 세 바퀴 중 가장 빠른 것)");
        OrderApi plain = new OrderService();
        OrderApi jdk = (OrderApi) Proxy.newProxyInstance(OrderApi.class.getClassLoader(), new Class<?>[] { OrderApi.class }, new TxHandler(plain));
        Hooks.target = plain;
        OrderService sub = (OrderService) makeSubclass(false).getConstructor().newInstance();
        LOG_OFF = true;
        System.out.printf("   직접 호출                   %6.2f ns/번%n", time(plain));
        OrderApi jdkPlain = (OrderApi) Proxy.newProxyInstance(OrderApi.class.getClassLoader(), new Class<?>[] { OrderApi.class }, (x, m, args) -> m.invoke(plain, args));
        System.out.printf("   JDK 프록시(바로 m.invoke)     %6.2f ns/번%n", time(jdkPlain));
        System.out.printf("   JDK 프록시(TxHandler)        %6.2f ns/번   ← 매번 getMethod + 어노테이션 확인 + invoke%n", time(jdk));
        System.out.printf("   생성한 하위 클래스(super)    %6.2f ns/번   ← 보통의 가상 호출 + 정적 호출 두 번%n", time(sub));
    }
    static boolean LOG_OFF = false;
    static String tryHash(Object p) { try { return String.valueOf(p.hashCode()); } catch (NullPointerException e) { return "NullPointerException (int로 못 바꿈)"; } }
    static double time(OrderApi o) {
        LOG.clear();
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 4; r++) {
            long t = System.nanoTime(), h = 0;
            for (int i = 0; i < 10_000_000; i++) h += o.audit("x").length();
            if (r > 0) best = Math.min(best, System.nanoTime() - t);
            if (h == 42) System.out.print("");
        }
        LOG.clear();
        return best / 1e7;
    }

    /** OrderService를 상속해 public·non-final 메서드를 덮어쓰는 클래스를 ClassFile API로 만들어요. */
    static final Map<Boolean, Class<?>> SUBS = new HashMap<>();
    static Class<?> makeSubclass(boolean delegate) throws Exception {
        if (SUBS.containsKey(delegate)) return SUBS.get(delegate);
        ClassDesc self = ClassDesc.of("ProxyLab$OrderService$$" + (delegate ? "Delegating" : "Subclassing"));
        ClassDesc sup = ClassDesc.of("ProxyLab$OrderService"), hooks = ClassDesc.of("ProxyLab$Hooks"), str = ConstantDescs.CD_String;
        MethodTypeDesc mt = MethodTypeDesc.of(str, str), hookT = MethodTypeDesc.of(ConstantDescs.CD_void, str);
        byte[] bytes = ClassFile.of().build(self, cb -> {
            cb.withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_SUPER).withSuperclass(sup);
            cb.withMethod("<init>", MethodTypeDesc.of(ConstantDescs.CD_void), ClassFile.ACC_PUBLIC,
                    mb -> mb.withCode(c -> c.aload(0).invokespecial(sup, "<init>", MethodTypeDesc.of(ConstantDescs.CD_void)).return_()));
            for (String name : new String[] { "place", "audit" }) {
                cb.withMethod(name, mt, ClassFile.ACC_PUBLIC, mb -> mb.withCode(c -> {
                    c.ldc(name).invokestatic(hooks, "before", hookT);
                    if (delegate) c.getstatic(hooks, "target", ConstantDescs.CD_Object).checkcast(sup).aload(1).invokevirtual(sup, name, mt);   // 진짜 대상에게
                    else c.aload(0).aload(1).invokespecial(sup, name, mt);                                                                  // 내 상위 클래스 몸통
                    c.astore(2).ldc(name).invokestatic(hooks, "after", hookT).aload(2).areturn();
                }));
            }
        });
        Class<?> c = MethodHandles.lookup().defineClass(bytes);
        SUBS.put(delegate, c);
        return c;
    }
}

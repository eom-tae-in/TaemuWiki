import java.lang.annotation.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import static java.lang.annotation.ElementType.*;
import static java.lang.annotation.RetentionPolicy.*;

/**
 * 19-03 어노테이션 심화 — ① 메타 어노테이션(@Inherited·@Repeatable), ② 메타 어노테이션 합성(프레임워크 방식),
 * ③ 타입 어노테이션(TYPE_USE) 읽기와 읽을 수 없는 곳, ④ 매개변수 이름(-parameters), ⑤ 어노테이션 객체와 조회 비용.
 *   javac -d out AnnoLab.java && java -Dstdout.encoding=UTF-8 -cp out AnnoLab
 */
public class AnnoLab {
    // ① 메타 어노테이션
    @Inherited @Retention(RUNTIME) @interface Tag { String value(); }
    @Retention(RUNTIME) @Repeatable(Roles.class) @interface Role { String value(); }
    @Retention(RUNTIME) @interface Roles { Role[] value(); }
    @Tag("base") @Role("admin") @Role("user") static class Base { @Tag("m") public void run() {} }
    static class Child extends Base { @Override public void run() {} }
    @Tag("iface") interface Marked {}
    static class Impl implements Marked {}

    // ② 합성: @Service에 @Component가 붙어 있음 (Spring 방식)
    @Retention(RUNTIME) @Target(ANNOTATION_TYPE) @interface Stereotype {}
    @Stereotype @Retention(RUNTIME) @Target({ TYPE, ANNOTATION_TYPE }) @interface Component { String value() default ""; }
    @Component @Retention(RUNTIME) @Target(TYPE) @interface Service { String value() default ""; }
    @Service("orders") static class OrderService {}

    // ③ 타입 어노테이션
    @Retention(RUNTIME) @Target(TYPE_USE) @interface NonNull {}
    @Retention(RUNTIME) @Target(TYPE_USE) @interface Positive {}
    static Map<@NonNull String, List<@Positive Integer>> scores;
    static @NonNull String @NonNull [] names;
    static <T extends @NonNull Comparable<T>> @NonNull T max(List<? extends @NonNull T> xs) throws @NonNull IllegalStateException {
        Object o = (@NonNull Object) xs.get(0);                     // 캐스팅의 타입 어노테이션 — 클래스 파일에는 있지만 리플렉션으로는 못 읽음
        return null;
    }

    // ⑤ 값 종류
    enum Level { LOW, HIGH }
    @Retention(RUNTIME) @interface Config { String name(); int[] ports() default { 80 }; Class<?> type() default Object.class; Level level() default Level.LOW; Tag tag() default @Tag("기본"); }
    @Config(name = "api", ports = { 80, 443 }, level = Level.HIGH) static class Api {}

    public static void main(String[] a) throws Throwable {
        System.out.println("① 메타 어노테이션 — @Inherited, @Repeatable");
        System.out.println("   Child.getAnnotation(Tag)         = " + Child.class.getAnnotation(Tag.class) + "   ← @Inherited로 상위 클래스에서");
        System.out.println("   Child.getDeclaredAnnotation(Tag) = " + Child.class.getDeclaredAnnotation(Tag.class));
        System.out.println("   Impl.getAnnotation(Tag)          = " + Impl.class.getAnnotation(Tag.class) + "   ← 인터페이스에서는 상속 안 됨");
        System.out.println("   Child.run 메서드의 Tag           = " + Child.class.getMethod("run").getAnnotation(Tag.class) + "   ← 재정의한 메서드는 물려받지 않음");
        System.out.println("   Base.getAnnotation(Role)         = " + Base.class.getAnnotation(Role.class) + "   ← 두 개면 컨테이너로 들어감");
        System.out.println("   Base.getAnnotation(Roles)        = " + Base.class.getAnnotation(Roles.class));
        System.out.println("   Base.getAnnotationsByType(Role)  = " + Arrays.toString(Base.class.getAnnotationsByType(Role.class)));
        System.out.println("   Base의 실제 어노테이션 목록       = " + Arrays.toString(Base.class.getDeclaredAnnotations()));

        System.out.println("\n② 메타 어노테이션 합성 — 표준 API는 한 단계만, 프레임워크는 끝까지 찾아요");
        System.out.println("   OrderService.isAnnotationPresent(Component) = " + OrderService.class.isAnnotationPresent(Component.class));
        System.out.println("   직접 만든 findMeta(OrderService, Component) = " + findMeta(OrderService.class, Component.class, new HashSet<>()));
        System.out.println("   직접 만든 findMeta(OrderService, Stereotype) = " + findMeta(OrderService.class, Stereotype.class, new HashSet<>()));

        System.out.println("\n③ 타입 어노테이션 (Java 8, TYPE_USE)");
        AnnotatedType ft = AnnoLab.class.getDeclaredField("scores").getAnnotatedType();
        System.out.println("   scores: " + describe(ft));
        AnnotatedType nt = AnnoLab.class.getDeclaredField("names").getAnnotatedType();
        System.out.println("   names : " + describe(nt));
        Method max = AnnoLab.class.getDeclaredMethod("max", List.class);
        System.out.println("   max 반환: " + describe(max.getAnnotatedReturnType()) + " · 타입 변수 경계: " + describe(max.getTypeParameters()[0].getAnnotatedBounds()[0])
                + " · 매개변수: " + describe(max.getAnnotatedParameterTypes()[0]) + " · throws: " + describe(max.getAnnotatedExceptionTypes()[0]));
        System.out.println("   필드의 '선언 어노테이션'으로는 안 보여요: scores.getAnnotations() = " + Arrays.toString(AnnoLab.class.getDeclaredField("scores").getAnnotations()));

        System.out.println("\n④ 매개변수 이름 — -parameters 없이 / 있게 컴파일");
        Path dir = Files.createTempDirectory("params");
        Files.writeString(dir.resolve("Ctl.java"), "public class Ctl { public String find(String userId, int page) { return userId + page; } }");
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        for (String[] opts : new String[][] { {}, { "-parameters" } }) {
            Path out = Files.createDirectories(dir.resolve(opts.length == 0 ? "plain" : "params"));
            List<String> args = new ArrayList<>(List.of(opts)); args.addAll(List.of("-d", out.toString(), dir.resolve("Ctl.java").toString()));
            jc.run(null, null, null, args.toArray(String[]::new));
            try (var cl = new java.net.URLClassLoader(new java.net.URL[] { out.toUri().toURL() })) {
                Method m = cl.loadClass("Ctl").getMethod("find", String.class, int.class);
                System.out.printf("   %-14s → %s (isNamePresent=%s)%n", opts.length == 0 ? "javac" : "javac -parameters", Arrays.stream(m.getParameters()).map(Parameter::getName).toList(), m.getParameters()[0].isNamePresent());
            }
        }

        System.out.println("\n⑤ 어노테이션 객체의 정체와 조회 비용");
        Config c = Api.class.getAnnotation(Config.class);
        System.out.println("   값: " + c);
        System.out.println("   클래스 " + c.getClass().getName() + " · 프록시? " + Proxy.isProxyClass(c.getClass()) + " · annotationType() " + c.annotationType().getSimpleName());
        System.out.println("   같은 걸 두 번 꺼내면 == ? " + (c == Api.class.getAnnotation(Config.class)) + " · equals ? " + c.equals(Api.class.getAnnotation(Config.class)));
        int[] p = c.ports(); p[0] = 9999;
        System.out.println("   ports() 배열을 고쳐도 다음 호출엔 원래대로: " + Arrays.toString(c.ports()) + " (매번 복사본)");
        RUN = Base.class.getMethod("run"); CFG = c;
        for (int r = 0; r < 3; r++) for (int k = 0; k < 4; k++) loop(k, 1_000_000);
        String[] labels = { "Class.getAnnotation (캐시됨)", "Method.getAnnotation", "어노테이션 값 읽기 c.name()", "배열 값 읽기 c.ports() (복사)" };
        for (int k = 0; k < 4; k++) { final int kk = k; long best = Long.MAX_VALUE; for (int r = 0; r < 3; r++) { long t = System.nanoTime(); loop(kk, 5_000_000); best = Math.min(best, System.nanoTime() - t); } System.out.printf("   %-34s %6.1f ns/번%n", labels[k], best / 5e6); }
    }
    static Method RUN; static Config CFG;
    static void loop(int k, int n) {
        long h = 0;
        switch (k) {
            case 0 -> { for (int i = 0; i < n; i++) h += System.identityHashCode(Api.class.getAnnotation(Config.class)) & 1; }
            case 1 -> { for (int i = 0; i < n; i++) h += System.identityHashCode(RUN.getAnnotation(Tag.class)) & 1; }
            case 2 -> { for (int i = 0; i < n; i++) h += CFG.name().length(); }
            default -> { for (int i = 0; i < n; i++) h += CFG.ports().length; }
        }
        sink = h;
    }

    static <A extends Annotation> A findMeta(AnnotatedElement e, Class<A> want, Set<Class<?>> seen) {
        A direct = e.getAnnotation(want);
        if (direct != null) return direct;
        for (Annotation an : e.getAnnotations()) {
            Class<? extends Annotation> t = an.annotationType();
            if (t.getPackageName().equals("java.lang.annotation") || !seen.add(t)) continue;
            A found = findMeta(t, want, seen);
            if (found != null) return found;
        }
        return null;
    }
    static String describe(AnnotatedType t) {
        String own = Arrays.stream(t.getAnnotations()).map(x -> "@" + x.annotationType().getSimpleName()).reduce("", (x, y) -> x + y + " ");
        if (t instanceof AnnotatedParameterizedType p)
            return own + ((ParameterizedType) p.getType()).getRawType().getTypeName().replaceAll(".*\\.", "") + "<" + String.join(", ", Arrays.stream(p.getAnnotatedActualTypeArguments()).map(AnnoLab::describe).toList()) + ">";
        if (t instanceof AnnotatedArrayType arr) return describe(arr.getAnnotatedGenericComponentType()) + " " + own + "[]";
        if (t instanceof AnnotatedWildcardType w) return own + "? extends " + describe(w.getAnnotatedUpperBounds()[0]);
        return own + t.getType().getTypeName().replaceAll(".*\\.", "");
    }
    static volatile Object sink;
}

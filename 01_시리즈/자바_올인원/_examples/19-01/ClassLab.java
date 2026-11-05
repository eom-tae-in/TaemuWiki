import java.lang.invoke.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/**
 * 19-01 Class 객체와 런타임 타입 정보 — ① Class를 얻는 세 가지와 같은 객체인가, ② 종류별 이름 다섯 가지,
 * ③ 같은 이름 다른 로더, ④ 종류를 묻는 메서드들, ⑤ 지워진 제네릭과 남아 있는 제네릭 정보, ⑥ Class 객체는 락이기도 하다.
 *   javac -d out ClassLab.java && java -Dstdout.encoding=UTF-8 -cp out ClassLab
 */
public class ClassLab {
    static class Init { static { System.out.println("     (Init 초기화됨)"); } static int x = 1; }
    static class Nested {}
    class Inner {}
    record Point(int x, int y) {}
    enum Coin { HEADS, TAILS { @Override public String toString() { return "뒷면"; } } }
    sealed interface Shape permits Circle, Square {}
    record Circle(double r) implements Shape {}
    record Square(double s) implements Shape {}
    abstract static class TypeRef<T> { Type type() { return ((ParameterizedType) getClass().getGenericSuperclass()).getActualTypeArguments()[0]; } }
    static Map<String, List<Integer>> table;
    static <T extends Comparable<T>> List<T> sorted(Collection<T> c) { return null; }
    static synchronized void lockedStatic() { try { Thread.sleep(300); } catch (InterruptedException e) { } }

    public static void main(String[] a) throws Throwable {
        System.out.println("① Class를 얻는 세 가지");
        Class<?> c1 = String.class, c2 = "hi".getClass(), c3 = Class.forName("java.lang.String");
        System.out.println("   String.class == \"hi\".getClass() == Class.forName(\"java.lang.String\") → " + (c1 == c2 && c2 == c3));
        System.out.println("   Init.class 리터럴:");
        Class<?> lit = Init.class;
        System.out.println("     얻었지만 초기화 안 됨: " + lit.getSimpleName());
        System.out.println("   Class.forName(\"ClassLab$Init\"):");
        Class.forName("ClassLab$Init");
        System.out.println("   int.class=" + int.class + " · Integer.TYPE==int.class " + (Integer.TYPE == int.class) + " · void.class=" + void.class + " · int[].class.getSuperclass()=" + int[].class.getSuperclass()
                + " · 인터페이스 " + Arrays.toString(int[].class.getInterfaces()));

        System.out.println("\n② 종류별 이름 — getName · getSimpleName · getCanonicalName · getTypeName · descriptorString");
        class Local {}
        Object anon = new Object() {};
        Runnable lambda = () -> {};
        MethodHandles.Lookup l = MethodHandles.lookup();
        byte[] hiddenBytes = java.lang.classfile.ClassFile.of().build(java.lang.constant.ClassDesc.of("ClassLab$Gen"), cb -> {});
        Class<?> hidden = l.defineHiddenClass(hiddenBytes, true).lookupClass();
        Object proxy = java.lang.reflect.Proxy.newProxyInstance(ClassLab.class.getClassLoader(), new Class<?>[] { Runnable.class }, (p, m, args) -> null);
        Object[][] kinds = { { "최상위", ClassLab.class }, { "정적 중첩", Nested.class }, { "내부(inner)", Inner.class }, { "지역", Local.class }, { "익명", anon.getClass() },
                { "람다", lambda.getClass() }, { "숨은 클래스", hidden }, { "동적 프록시", proxy.getClass() }, { "레코드", Point.class },
                { "enum 상수(몸통 있음)", Coin.TAILS.getClass() }, { "배열", String[][].class }, { "기본형 배열", int[].class }, { "기본형", int.class } };
        for (Object[] k : kinds) {
            Class<?> c = (Class<?>) k[1];
            System.out.printf("   %-22s %-40s | %-12s | %-24s | %-22s | %s%n", k[0], c.getName().replaceAll("0x[0-9a-f]+", "0x…"), c.getSimpleName().replaceAll("0x[0-9a-f]+", "0x…"), c.getCanonicalName(),
                    c.getTypeName().replaceAll("0x[0-9a-f]+", "0x…"), c.descriptorString().replaceAll("0x[0-9a-f]+", "0x…"));
        }
        System.out.println("   Coin.TAILS.getClass()=" + Coin.TAILS.getClass().getName() + " · getDeclaringClass()=" + Coin.TAILS.getDeclaringClass().getSimpleName() + " · isEnum() " + Coin.TAILS.getClass().isEnum());

        System.out.println("\n③ 같은 이름, 다른 로더 → 다른 Class");
        Path dir = Path.of(ClassLab.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (URLClassLoader other = new URLClassLoader(new URL[] { dir.toUri().toURL() }, null)) {      // 부모 위임 없이 같은 폴더에서
            Class<?> mine = Point.class, theirs = other.loadClass("ClassLab$Point");
            System.out.println("   이름 같음 " + mine.getName().equals(theirs.getName()) + " · 같은 Class? " + (mine == theirs) + " · 로더 " + mine.getClassLoader().getName() + " vs " + theirs.getClassLoader().getClass().getSimpleName());
            Constructor<?> k = theirs.getDeclaredConstructors()[0];
            k.setAccessible(true);
            Object p = k.newInstance(1, 2);
            System.out.println("   다른 로더의 Point 객체 instanceof Point → " + (p instanceof Point));
            try { Point x = (Point) p; } catch (ClassCastException e) { System.out.println("   (Point) 캐스팅 → " + e.getMessage().replaceAll("@[0-9a-f]+", "@…")); }
        }

        System.out.println("\n④ 종류를 묻는 메서드");
        for (Class<?> c : new Class<?>[] { Shape.class, Circle.class, Coin.class, Coin.TAILS.getClass(), Inner.class, anon.getClass(), lambda.getClass(), hidden, Runnable.class, int[].class }) {
            List<String> f = new ArrayList<>();
            if (c.isInterface()) f.add("interface"); if (c.isRecord()) f.add("record"); if (c.isEnum()) f.add("enum"); if (c.isSealed()) f.add("sealed→" + Arrays.stream(c.getPermittedSubclasses()).map(x -> x.getName().replace("ClassLab$", "")).toList());
            if (c.isArray()) f.add("array of " + c.getComponentType()); if (c.isHidden()) f.add("hidden"); if (c.isSynthetic()) f.add("synthetic");
            if (c.isAnonymousClass()) f.add("anonymous"); if (c.isMemberClass()) f.add("member"); if (c.isLocalClass()) f.add("local");
            String nh = c.getNestHost() == c ? "자기" : c.getNestHost().getSimpleName();
            System.out.printf("   %-28s %-58s 둥지 주인 %-8s accessFlags %s%n", (c.getSimpleName().isEmpty() ? c.getName() : c.getSimpleName()).replaceAll("0x[0-9a-f]+", "0x…"), f, nh, c.accessFlags());
        }

        System.out.println("\n⑤ 제네릭 — 객체에는 지워지고, 선언에는 남아요");
        System.out.println("   new ArrayList<String>().getClass() == new ArrayList<Integer>().getClass() → " + (new ArrayList<String>().getClass() == new ArrayList<Integer>().getClass()));
        System.out.println("   필드 table의 getType()=" + ClassLab.class.getDeclaredField("table").getType().getName() + " · getGenericType()=" + ClassLab.class.getDeclaredField("table").getGenericType());
        Method m = ClassLab.class.getDeclaredMethod("sorted", Collection.class);
        System.out.println("   메서드 sorted: 타입 변수 " + Arrays.stream(m.getTypeParameters()).map(t -> t.getName() + " extends " + Arrays.toString(t.getBounds())).toList() + " · 반환 " + m.getGenericReturnType());
        System.out.println("   ArrayList의 getGenericSuperclass()=" + ArrayList.class.getGenericSuperclass() + " · getGenericInterfaces()[0]=" + ArrayList.class.getGenericInterfaces()[0]);
        Type t = new TypeRef<Map<String, List<Integer>>>() {}.type();
        System.out.println("   익명 하위 클래스로 붙잡은 타입(TypeRef): " + t + " (" + t.getClass().getSimpleName() + ")");

        System.out.println("\n⑥ Class 객체는 락이기도 해요 — static synchronized 메서드는 Class 객체의 모니터를 잡아요");
        Thread holder = Thread.ofPlatform().start(ClassLab::lockedStatic);
        Thread.sleep(50);
        Thread other = Thread.ofPlatform().name("other").start(() -> { synchronized (ClassLab.class) { } });
        Thread.sleep(50);
        System.out.println("   static synchronized 실행 중에 synchronized (ClassLab.class)를 시도한 스레드 상태: " + other.getState());
        holder.join(); other.join();
    }
}

import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;

/**
 * 19-02 리플렉션 API — ① 멤버 찾기(getXxx vs getDeclaredXxx, 다리 메서드), ② 부르기와 예외 포장, ③ 접근 검사와 강한 캡슐화,
 * ④ final 필드를 바꾸면, ⑤ 비용(직접 호출 vs Method.invoke vs 매번 찾기).
 *   javac -d out ReflectLab.java && java -Dstdout.encoding=UTF-8 -cp out ReflectLab
 */
public class ReflectLab {
    public static class Animal { public String name = "동물"; protected int legs = 4; private int secret = 1; public String sound() { return "..."; } private String hidden() { return "숨김"; } }
    public static class Dog extends Animal implements Comparable<Dog> {
        public String breed = "진돗개"; private int age = 3;
        public Dog() {}
        private Dog(int age) { this.age = age; }
        @Override public String sound() { return "멍"; }
        public int compareTo(Dog o) { return Integer.compare(age, o.age); }        // 컴파일러가 다리 메서드 compareTo(Object)를 만듦
        public static int twice(int x) { if (x < 0) throw new IllegalArgumentException("음수 " + x); return x * 2; }
        public String join(String sep, String... parts) { return String.join(sep, parts); }
    }
    static class Finals { final int constant = 1; final Integer boxed = 2; final int assigned; static final int STATIC = 4; Finals() { assigned = 3; } }
    record Point(int x, int y) {}

    public static void main(String[] a) throws Throwable {
        System.out.println("① 멤버 찾기");
        System.out.printf("   getFields() %s%n   getDeclaredFields() %s%n", names(Dog.class.getFields()), names(Dog.class.getDeclaredFields()));
        System.out.printf("   getMethods() %d개(Object 것 포함, public만) · getDeclaredMethods() %s%n", Dog.class.getMethods().length, Arrays.stream(Dog.class.getDeclaredMethods())
                .map(m -> m.getName() + "(" + Arrays.stream(m.getParameterTypes()).map(Class::getSimpleName).reduce((x, y) -> x + "," + y).orElse("") + ")" + (m.isBridge() ? "[다리]" : "") + (m.isVarArgs() ? "[가변]" : "")).sorted().toList());
        System.out.printf("   getConstructors() %d개 · getDeclaredConstructors() %d개%n", Dog.class.getConstructors().length, Dog.class.getDeclaredConstructors().length);
        try { Dog.class.getMethod("hidden"); } catch (NoSuchMethodException e) { System.out.println("   getMethod(\"hidden\") → NoSuchMethodException (private이고 상위 클래스 것)"); }
        System.out.println("   getDeclaredMethod 상위 클래스의 private: " + Animal.class.getDeclaredMethod("hidden"));
        Method sound = Animal.class.getMethod("sound");
        System.out.println("   Animal.sound를 Dog 객체에 invoke → " + sound.invoke(new Dog()) + " (가상 호출 — 재정의된 것)");

        System.out.println("\n② 부르기 — 예외와 인자");
        Method twice = Dog.class.getMethod("twice", int.class);
        System.out.println("   twice.invoke(null, 21) → " + twice.invoke(null, 21) + " (static이면 대상 null, int는 자동 박싱)");
        try { twice.invoke(null, -1); } catch (InvocationTargetException e) { System.out.println("   twice(-1) → InvocationTargetException, getCause()=" + e.getCause()); }
        try { twice.invoke(null, "21"); } catch (IllegalArgumentException e) { System.out.println("   twice(\"21\") → IllegalArgumentException: " + e.getMessage()); }
        try { twice.invoke(null, 21L); } catch (IllegalArgumentException e) { System.out.println("   twice(21L) → IllegalArgumentException: " + e.getMessage() + " (long→int 좁히기는 안 됨)"); }
        System.out.println("   twice.invoke(null, (short) 21) → " + twice.invoke(null, (short) 21) + " (short→int 넓히기는 됨)");
        Method join = Dog.class.getMethod("join", String.class, String[].class);
        System.out.println("   가변 인자: join.invoke(dog, \"-\", new String[]{\"a\",\"b\"}) → " + join.invoke(new Dog(), "-", new String[] { "a", "b" }));
        try { join.invoke(new Dog(), "-", "a", "b"); } catch (IllegalArgumentException e) { System.out.println("   join.invoke(dog, \"-\", \"a\", \"b\") → IllegalArgumentException: " + e.getMessage()); }

        System.out.println("\n③ 접근 검사");
        Field vault = Vault.class.getDeclaredField("code");
        Vault v = new Vault();
        try { vault.get(v); } catch (IllegalAccessException e) { System.out.println("   다른 최상위 클래스의 private 필드 get → IllegalAccessException: " + e.getMessage()); }
        System.out.println("   canAccess=" + vault.canAccess(v) + " → setAccessible(true) → get = " + set(vault).get(v) + " (같은 모듈(이름 없는 모듈)이라 열어 줌)");
        Field secret = Animal.class.getDeclaredField("secret");
        Dog d = new Dog();
        System.out.println("   중첩 클래스 Animal의 private 필드는 setAccessible 없이도 get = " + secret.get(d) + " · canAccess=" + secret.canAccess(d) + " (같은 둥지 — 19-01)");
        Constructor<Dog> priv = Dog.class.getDeclaredConstructor(int.class);
        priv.setAccessible(true);
        System.out.println("   private 생성자로 만들기: age=" + Dog.class.getDeclaredField("age").getInt(priv.newInstance(7)));
        Field value = String.class.getDeclaredField("value");
        try { value.setAccessible(true); System.out.println("   String.value 열림!"); }
        catch (InaccessibleObjectException e) { System.out.println("   String.value.setAccessible(true) → InaccessibleObjectException: " + e.getMessage()); }
        System.out.println("   trySetAccessible() → " + value.trySetAccessible() + " (예외 대신 false)");
        Method mod = Class.class.getDeclaredMethod("getModule");
        System.out.println("   public API는 리플렉션으로도 그냥: String.class.getModule() → " + mod.invoke(String.class));

        System.out.println("\n④ final 필드를 리플렉션으로 바꾸면 (JDK 25)");
        Finals f = new Finals();
        for (String n : new String[] { "constant", "boxed", "assigned" }) {
            Field fl = Finals.class.getDeclaredField(n);
            fl.setAccessible(true);
            fl.set(f, 9);
            System.out.printf("   %-9s set(9) 성공 → 리플렉션으로 읽기 %s · 코드로 읽기 %s%n", n, fl.get(f), switch (n) { case "constant" -> f.constant; case "boxed" -> f.boxed; default -> f.assigned; });
        }
        Field st = Finals.class.getDeclaredField("STATIC");
        st.setAccessible(true);
        try { st.set(null, 9); } catch (IllegalAccessException e) { System.out.println("   static final → IllegalAccessException: " + e.getMessage()); }
        Field px = Point.class.getDeclaredField("x");
        px.setAccessible(true);
        try { px.set(new Point(1, 2), 9); } catch (IllegalAccessException e) { System.out.println("   레코드 필드 → IllegalAccessException: " + e.getMessage()); }

        System.out.println("\n⑤ 비용 (호출 1천만 번씩 세 바퀴 중 가장 빠른 것, 데운 뒤 · 대략)");
        Dog target = new Dog();
        for (int r = 0; r < 2; r++) { direct(target, 2_000_000); invoke(target, 2_000_000); lookupInvoke(target, 200_000); fieldGet(target, 2_000_000); }
        System.out.printf("   %-34s %6.2f ns/번%n", "직접 호출 target.sound()", best(() -> direct(target, 10_000_000)));
        System.out.printf("   %-34s %6.2f ns/번%n", "미리 찾아 둔 Method.invoke", best(() -> invoke(target, 10_000_000)));
        for (int r = 0; r < 2; r++) mapInvoke(target, 2_000_000);
        System.out.printf("   %-34s %6.2f ns/번%n", "Map에 넣어 둔 Method.invoke", best(() -> mapInvoke(target, 10_000_000)));
        System.out.printf("   %-34s %6.2f ns/번%n", "매번 getMethod + invoke", best(() -> lookupInvoke(target, 10_000_000)));
        System.out.printf("   %-34s %6.2f ns/번%n", "미리 찾아 둔 Field.get", best(() -> fieldGet(target, 10_000_000)));
    }
    static final Method SOUND;
    static final Field BREED;
    static { try { SOUND = Dog.class.getMethod("sound"); BREED = Dog.class.getField("breed"); } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); } }
    static void direct(Dog t, int n) { long h = 0; for (int i = 0; i < n; i++) h += t.sound().length(); sink = h; }
    static void invoke(Dog t, int n) { long h = 0; try { for (int i = 0; i < n; i++) h += ((String) SOUND.invoke(t)).length(); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); } sink = h; }
    static void lookupInvoke(Dog t, int n) { long h = 0; try { for (int i = 0; i < n; i++) h += ((String) Dog.class.getMethod("sound").invoke(t)).length(); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); } sink = h; }
    static final Map<String, Method> CACHE = new HashMap<>(Map.of("sound", SOUND_FOR_MAP()));
    static Method SOUND_FOR_MAP() { try { return Dog.class.getMethod("sound"); } catch (NoSuchMethodException e) { throw new RuntimeException(e); } }
    static void mapInvoke(Dog t, int n) { long h = 0; try { for (int i = 0; i < n; i++) h += ((String) CACHE.get("sound").invoke(t)).length(); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); } sink = h; }
    static void fieldGet(Dog t, int n) { long h = 0; try { for (int i = 0; i < n; i++) h += ((String) BREED.get(t)).length(); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); } sink = h; }
    static double best(Runnable r) { long b = Long.MAX_VALUE; for (int k = 0; k < 3; k++) { long t = System.nanoTime(); r.run(); b = Math.min(b, System.nanoTime() - t); } return b / 1e7; }
    static <T extends AccessibleObject> T set(T o) { o.setAccessible(true); return o; }
    static List<String> names(Member[] ms) { return Arrays.stream(ms).map(x -> x.getDeclaringClass().getSimpleName() + "." + x.getName()).toList(); }
    static volatile Object sink;
}

class Vault { private String code = "1234"; }

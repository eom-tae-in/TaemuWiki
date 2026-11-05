import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 04-16 실습 — Object의 메서드 지도, 배열·인터페이스와 Object, java.util.Objects
 *   java ObjectMap.java
 */
public class ObjectMap {
    interface Greeter { String hi(); }
    record Point(int x, int y) {}

    public static void main(String[] args) {
        System.out.println("Object가 선언한 메서드 (JDK " + Runtime.version().feature() + "):");
        Arrays.stream(Object.class.getDeclaredMethods())
              .filter(m -> !Modifier.isPrivate(m.getModifiers()))
              .sorted(Comparator.comparing(Method::getName).thenComparing(m -> m.getParameterCount()))
              .forEach(m -> {
                  Deprecated d = m.getAnnotation(Deprecated.class);
                  System.out.printf("  %-70s%s%n",
                          m.toGenericString().replaceAll("java\\.lang\\.", ""),
                          d == null ? "" : "  @Deprecated(since=" + d.since() + ", forRemoval=" + d.forRemoval() + ")");
              });
        System.out.println("Object의 필드 수 = " + Object.class.getDeclaredFields().length
                + ", 부모 = " + Object.class.getSuperclass());

        int[] arr = {1, 2};
        Object o1 = arr;                                   // 배열도 Object
        Greeter g = () -> "안녕";
        Object o2 = g;                                     // 인터페이스 타입도 Object에 대입 가능
        System.out.println("int[]의 부모 = " + arr.getClass().getSuperclass().getName() + ", toString = " + o1);
        System.out.println("인터페이스 변수로 Object 메서드 호출: g.hashCode() == g.hashCode() → " + (g.hashCode() == g.hashCode())
                + ", g.getClass().isHidden() = " + g.getClass().isHidden());

        Object p = new Object();
        System.out.println("new Object(): toString = " + p + ", equals(자기) = " + p.equals(p) + ", equals(새것) = " + p.equals(new Object()));

        Point a = null, b = new Point(1, 2);
        System.out.println("Objects.equals(null, b) = " + Objects.equals(a, b) + ", Objects.hash(1, 2) = " + Objects.hash(1, 2)
                + ", Objects.toString(null, \"없음\") = " + Objects.toString(a, "없음"));
        try { Objects.requireNonNull(a, "point는 필수예요"); }
        catch (NullPointerException e) { System.out.println("Objects.requireNonNull → " + e.getMessage()); }
        List<Object> mixed = List.of("문자열", 42, b, arr.length);
        System.out.println("List<Object> = " + mixed);
    }
}

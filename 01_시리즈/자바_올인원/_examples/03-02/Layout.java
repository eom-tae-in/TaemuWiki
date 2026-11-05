/**
 * 03-02 🔬 — HotSpot은 필드를 어떻게 배치할까? (JVM 내부 API로 필드 위치를 엿봐요)
 *   javac --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -d out Layout.java
 *   java  --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp out Layout
 * ⚠️ jdk.internal.misc.Unsafe는 JDK 내부용이에요. 관찰 실험에만 쓰고, 실제 코드에서는 쓰지 않아요.
 */
import jdk.internal.misc.Unsafe;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Comparator;

public class Layout {
    static class Mixed {          // 선언 순서: boolean, long, byte, int, char
        boolean flag;
        long id;
        byte level;
        int count;
        char grade;
    }

    public static void main(String[] args) {
        Unsafe u = Unsafe.getUnsafe();
        Field[] fields = Mixed.class.getDeclaredFields();
        Arrays.sort(fields, Comparator.comparingLong(u::objectFieldOffset));
        for (Field f : fields) {
            System.out.printf("오프셋 %2d  %-8s %s%n", u.objectFieldOffset(f), f.getType(), f.getName());
        }
        System.out.println("boolean[] 원소 간격 = " + u.arrayIndexScale(boolean[].class) + "바이트");
        System.out.println("int[]     원소 간격 = " + u.arrayIndexScale(int[].class) + "바이트");
        System.out.println("long[]    원소 간격 = " + u.arrayIndexScale(long[].class) + "바이트");
        System.out.println("Object[]  원소 간격 = " + u.arrayIndexScale(Object[].class) + "바이트 (압축된 참조)");
    }
}

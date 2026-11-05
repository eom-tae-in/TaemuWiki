import jdk.internal.misc.Unsafe;
import java.lang.reflect.Field;

/**
 * 04-05 🔬 — static 필드는 어디에 사나 (⚙️ HotSpot, JDK 내부 API로 관찰만)
 *   javac --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -d out StaticWhere.java
 *   java  --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp out StaticWhere
 */
public class StaticWhere {
    static class Counter {
        static int total = 7;
        int count;
    }
    public static void main(String[] args) throws Exception {
        Unsafe u = Unsafe.getUnsafe();
        Field f = Counter.class.getDeclaredField("total");
        Object base = u.staticFieldBase(f);
        long off = u.staticFieldOffset(f);
        System.out.println("static 필드 total이 들어 있는 객체 = " + base);
        System.out.println("그 객체 == Counter.class ? " + (base == Counter.class));
        System.out.println("Class 객체 안의 위치 = +" + off + ", 지금 그 칸의 값 = " + u.getInt(base, off)
                + "  ← 칸은 있지만 아직 초기화 전(준비 단계의 0)");
        int t = Counter.total;                       // 첫 사용 → 클래스 초기화 → total = 7
        System.out.println("Counter.total을 한 번 읽은 뒤 그 칸의 값 = " + u.getInt(base, off));
    }
}

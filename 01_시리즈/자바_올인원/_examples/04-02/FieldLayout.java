import jdk.internal.misc.Unsafe;

/**
 * 04-02 🔬 — 필드가 실제로 놓이는 위치 (⚙️ HotSpot, JDK 내부 API로 관찰만)
 *   javac --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -d out FieldLayout.java
 *   java  --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp out FieldLayout
 *   (-XX:+UseCompactObjectHeaders 를 붙여 비교해 보세요)
 */
public class FieldLayout {
    static class Point   { int x; int y; }
    static class PointId { int x; int y; long id; }   // 소스 순서: x, y, id

    static void show(Class<?> c, String... fields) throws Exception {
        Unsafe u = Unsafe.getUnsafe();
        StringBuilder sb = new StringBuilder(c.getSimpleName() + ": ");
        for (String f : fields) sb.append(f).append('@').append(u.objectFieldOffset(c.getDeclaredField(f))).append(' ');
        System.out.println(sb);
    }

    public static void main(String[] args) throws Exception {
        show(Point.class, "x", "y");          // x@12 y@16            → 24바이트
        show(PointId.class, "x", "y", "id");  // x@12 y@24 id@16      → 32바이트 (x가 머리말 뒤 빈틈을 채움)
    }
}

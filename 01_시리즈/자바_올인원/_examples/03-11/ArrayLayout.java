/**
 * 03-11 🔬 — 배열은 메모리에 어떻게 놓일까? (JDK 내부 API로 관찰만)
 *   javac --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -d out ArrayLayout.java
 *   java  --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp out ArrayLayout
 */
import jdk.internal.misc.Unsafe;

public class ArrayLayout {
    public static void main(String[] args) {
        Unsafe u = Unsafe.getUnsafe();
        int[] a = {10, 20, 30};
        long base = u.arrayBaseOffset(int[].class), scale = u.arrayIndexScale(int[].class);
        System.out.println("int[] 첫 원소 위치 = 객체 시작 + " + base + "바이트, 원소 간격 = " + scale + "바이트");
        System.out.println("객체 시작 + 0~11 → 머리말(마크 워드 8바이트 + 클래스 포인터 4바이트)");
        System.out.println("객체 시작 + 12 → length = " + u.getInt(a, 12L));
        for (int i = 0; i < a.length; i++) {
            long off = base + i * scale;
            System.out.println("a[" + i + "] 위치 = 시작 + " + base + " + " + i + "×" + scale + " = " + off + " → 값 " + u.getInt(a, off));
        }
        System.out.println("long[]   첫 원소 = +" + u.arrayBaseOffset(long[].class) + ", Object[] 첫 원소 = +" + u.arrayBaseOffset(Object[].class));
    }
}

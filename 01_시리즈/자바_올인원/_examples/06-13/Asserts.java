import java.util.*;

/** assert: 기본은 꺼져 있어요. -ea로 켰을 때만 검사 */
public class Asserts {
    static int evaluated = 0;
    static boolean check() { evaluated++; return true; }

    // 내부 불변식: 정렬된 배열에서만 이진 탐색이 맞아요
    static int find(int[] sorted, int key) {
        assert isSorted(sorted) : "정렬되지 않은 배열: " + Arrays.toString(sorted);
        return Arrays.binarySearch(sorted, key);
    }
    static boolean isSorted(int[] a) {
        for (int i = 1; i < a.length; i++) if (a[i - 1] > a[i]) return false;
        return true;
    }

    enum Color { RED, GREEN }
    static String hex(Color c) {
        switch (c) {
            case RED:   return "#F00";
            case GREEN: return "#0F0";
            default:    throw new AssertionError("알 수 없는 색: " + c);   // 도달 불가 표시 (assert와 달리 항상 동작)
        }
    }

    public static void main(String[] args) {
        System.out.println("assert 켜짐? " + Asserts.class.desiredAssertionStatus());

        assert check();                                   // 꺼져 있으면 check()가 아예 실행되지 않음
        System.out.println("check() 실행 횟수: " + evaluated);

        List<String> queue = new ArrayList<>(List.of("a", "b"));
        assert queue.remove("a");                         // ❌ 부수 효과가 있는 assert
        System.out.println("queue = " + queue + "   ← -ea 여부에 따라 결과가 달라져요!");

        try {
            System.out.println("find = " + find(new int[] {5, 1, 3}, 3));
        } catch (AssertionError e) {
            System.out.println("AssertionError: " + e.getMessage());
        }
        System.out.println(hex(Color.GREEN));
    }
}

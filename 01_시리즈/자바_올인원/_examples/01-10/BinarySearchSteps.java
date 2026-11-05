/**
 * 01-10 실습 2 — 정렬된 배열에서 찾기: 처음부터 훑기(O(n)) vs 이진 탐색(O(log n))의 "걸음 수"
 * 실행: java BinarySearchSteps.java
 */
public class BinarySearchSteps {
    static int linearSteps(int[] a, int target) {
        int steps = 0;
        for (int x : a) { steps++; if (x == target) break; }
        return steps;
    }

    static int binarySteps(int[] a, int target) {
        int low = 0, high = a.length - 1, steps = 0;
        while (low <= high) {
            steps++;
            int mid = (low + high) >>> 1;
            if (a[mid] < target) low = mid + 1;
            else if (a[mid] > target) high = mid - 1;
            else break;
        }
        return steps;
    }

    public static void main(String[] args) {
        System.out.println("     원소 수     처음부터 훑기   이진 탐색   (맨 끝 원소를 찾을 때)");
        for (int n : new int[]{1_000, 1_000_000, 100_000_000}) {
            int[] a = new int[n];
            for (int i = 0; i < n; i++) a[i] = i * 2;          // 정렬된 짝수 배열
            int target = a[n - 1];
            System.out.printf("  %,13d   %,13d   %,7d걸음%n", n, linearSteps(a, target), binarySteps(a, target));
        }
    }
}

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 01-10 실습 1 — 중복 회원 찾기: List.contains(O(n)) vs HashSet.contains(O(1))
 * 실행: java DuplicateCheck.java
 */
public class DuplicateCheck {
    static int countDupWithList(int[] ids) {
        List<Integer> seen = new ArrayList<>();
        int dup = 0;
        for (int id : ids) {
            if (seen.contains(id)) dup++;   // 리스트를 처음부터 끝까지 훑어요
            else seen.add(id);
        }
        return dup;
    }

    static int countDupWithSet(int[] ids) {
        Set<Integer> seen = new HashSet<>();
        int dup = 0;
        for (int id : ids) {
            if (!seen.add(id)) dup++;       // 해시로 바로 찾아가요
        }
        return dup;
    }

    public static void main(String[] args) {
        Random rnd = new Random(1);
        System.out.println("  회원 수      List 방식      HashSet 방식   (중복 수)");
        for (int n : new int[]{10_000, 20_000, 40_000, 80_000}) {
            int[] ids = new int[n];
            for (int i = 0; i < n; i++) ids[i] = rnd.nextInt(n * 10);

            countDupWithList(ids); countDupWithSet(ids);       // 데우기
            long t0 = System.nanoTime();
            int a = countDupWithList(ids);
            long t1 = System.nanoTime();
            int b = countDupWithSet(ids);
            long t2 = System.nanoTime();
            System.out.printf("  %,7d   %,9d ms   %,9.2f ms     (%d, %d)%n",
                    n, (t1 - t0) / 1_000_000, (t2 - t1) / 1e6, a, b);
        }
    }
}

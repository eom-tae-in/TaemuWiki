/**
 * 03-12 실습 — 다차원 배열과 Arrays 유틸
 *   java ArraysUtil.java
 */
import java.util.*;

public class ArraysUtil {
    public static void main(String[] args) {
        // 1) 2차원 배열 = 배열의 배열
        int[][] grid = new int[3][4];
        grid[1][2] = 7;
        System.out.println("grid.length = " + grid.length + ", grid[0].length = " + grid[0].length);
        System.out.println("toString     → " + Arrays.toString(grid).replaceAll("@[0-9a-f]+", "@…"));
        System.out.println("deepToString → " + Arrays.deepToString(grid));

        // 2) 가변 배열(jagged): 행마다 길이가 달라요
        int[][] triangle = new int[4][];
        for (int r = 0; r < triangle.length; r++) {
            triangle[r] = new int[r + 1];
            triangle[r][0] = triangle[r][r] = 1;
            for (int c = 1; c < r; c++) triangle[r][c] = triangle[r - 1][c - 1] + triangle[r - 1][c];
        }
        System.out.println("파스칼 삼각형 → " + Arrays.deepToString(triangle));

        // 3) 얕은 복사 vs 깊은 복사
        int[][] shallow = grid.clone();
        shallow[1][2] = 99;                        // 행 배열은 공유!
        System.out.println("clone 후 shallow[1][2] = 99 → grid[1][2] = " + grid[1][2]);
        int[][] deep = new int[grid.length][];
        for (int r = 0; r < grid.length; r++) deep[r] = grid[r].clone();
        deep[1][2] = 0;
        System.out.println("행마다 clone 후 deep[1][2] = 0 → grid[1][2] = " + grid[1][2]);

        // 4) 복사 도구
        int[] src = {1, 2, 3, 4, 5};
        System.out.println("copyOf(src, 7)        → " + Arrays.toString(Arrays.copyOf(src, 7)));
        System.out.println("copyOfRange(src, 1, 4) → " + Arrays.toString(Arrays.copyOfRange(src, 1, 4)));
        System.arraycopy(src, 0, src, 1, 4);      // 겹치는 구간도 안전
        System.out.println("arraycopy(src,0,src,1,4) → " + Arrays.toString(src));

        // 5) 비교
        int[] a = {1, 2, 3}, b = {1, 2, 3};
        System.out.println("a == b → " + (a == b) + ", Arrays.equals → " + Arrays.equals(a, b));
        int[][] g1 = {{1, 2}, {3}}, g2 = {{1, 2}, {3}};
        System.out.println("2차원 equals → " + Arrays.equals(g1, g2) + ", deepEquals → " + Arrays.deepEquals(g1, g2));
        System.out.println("mismatch({1,2,3},{1,9,3}) → " + Arrays.mismatch(new int[]{1, 2, 3}, new int[]{1, 9, 3}));
        System.out.println("compare({1,2},{1,3}) → " + Arrays.compare(new int[]{1, 2}, new int[]{1, 3}));

        // 6) 정렬과 검색
        int[] nums = {5, 3, 9, 1, 7};
        Arrays.sort(nums);
        System.out.println("sort → " + Arrays.toString(nums));
        System.out.println("binarySearch(7) → " + Arrays.binarySearch(nums, 7) + ", binarySearch(4) → " + Arrays.binarySearch(nums, 4) + "  (-(넣을 자리)-1)");
        Integer[] boxed = {5, 3, 9, 1, 7};
        Arrays.sort(boxed, Comparator.reverseOrder());   // 역순은 객체 배열에서만
        System.out.println("Integer[] 역순 → " + Arrays.toString(boxed));
        String[] words = {"바나나", "Apple", "사과", "banana"};
        Arrays.sort(words);
        System.out.println("String 정렬(코드 순) → " + Arrays.toString(words));

        // 7) 채우기
        int[] filled = new int[5];
        Arrays.fill(filled, -1);
        int[] squares = new int[5];
        Arrays.setAll(squares, i -> i * i);
        System.out.println("fill(-1) → " + Arrays.toString(filled) + ", setAll(i*i) → " + Arrays.toString(squares));

        // 8) asList의 함정
        String[] arr = {"가", "나", "다"};
        List<String> view = Arrays.asList(arr);
        view.set(0, "A");                          // 배열에 그대로 반영
        System.out.println("asList.set 후 원본 배열 → " + Arrays.toString(arr));
        try { view.add("라"); } catch (UnsupportedOperationException e) { System.out.println("asList.add → UnsupportedOperationException"); }
        int[] prim = {1, 2, 3};
        List<int[]> oops = Arrays.asList(prim);   // List<Integer>가 아니에요!
        System.out.println("Arrays.asList(int[]).size() → " + oops.size());
        System.out.println("Arrays.stream(int[]).boxed().toList() → " + Arrays.stream(prim).boxed().toList());
    }
}

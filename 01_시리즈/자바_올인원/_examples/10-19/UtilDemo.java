import java.util.*;
import java.util.stream.*;

/** 10-19 Collections·Arrays 유틸과 Arrays.asList 함정 — ①~⑧ */
public class UtilDemo {
    public static void main(String[] args) {
        // ① Arrays.asList: 크기 고정 + 배열과 연결
        String[] arr = {"a", "b", "c"};
        List<String> view = Arrays.asList(arr);
        view.set(0, "A");                      // 리스트를 고치면 배열이 바뀌고
        arr[2] = "C";                          // 배열을 고치면 리스트가 바뀌어요
        System.out.println("① 배열 " + Arrays.toString(arr) + " · 리스트 " + view + " / add → " + attempt(() -> view.add("d"))
                + " / remove → " + attempt(() -> view.remove(0)) + " / 클래스 " + view.getClass().getName());

        // ② 기본형 배열을 넘기면 원소가 하나
        int[] nums = {1, 2, 3};
        List<int[]> wrong = Arrays.asList(nums);
        List<Integer> right = Arrays.stream(nums).boxed().toList();
        System.out.println("② Arrays.asList(int[]) 크기 " + wrong.size() + " (원소 타입 int[]) / Arrays.stream(int[]).boxed().toList() → " + right
                + " / Arrays.asList(Integer[]) → " + Arrays.asList(new Integer[]{1, 2, 3}));

        // ③ removeIf: 지울 게 없으면 조용히, 있으면 예외
        List<String> fixed = Arrays.asList("x", "y");
        System.out.println("③ removeIf(일치 없음) → " + attempt(() -> fixed.removeIf(s -> s.equals("z")))
                + " / removeIf(일치 있음) → " + attempt(() -> fixed.removeIf(s -> s.equals("x")))
                + " / 고칠 수 있는 복사 → " + attempt(() -> { List<String> m = new ArrayList<>(fixed); m.add("z"); return m; }));

        // ④ binarySearch: 정렬돼 있어야 하고, 없으면 -(넣을 자리)-1
        int[] sorted = {10, 20, 30, 40};
        int[] unsorted = {40, 10, 30, 20};
        System.out.println("④ binarySearch(30)=" + Arrays.binarySearch(sorted, 30) + " · (25)=" + Arrays.binarySearch(sorted, 25)
                + " → 넣을 자리 " + (-Arrays.binarySearch(sorted, 25) - 1) + " / 정렬 안 된 배열에서 (40) → " + Arrays.binarySearch(unsorted, 40));

        // ⑤ 같은 객체를 여러 칸에: nCopies와 fill
        List<List<String>> rows = new ArrayList<>(Collections.nCopies(3, new ArrayList<>()));
        rows.get(0).add("한 줄에만?");
        int[][] grid = new int[3][];
        Arrays.fill(grid, new int[3]);
        grid[0][0] = 7;
        System.out.println("⑤ nCopies(3, new ArrayList) 후 0번에 add → " + rows + " / Arrays.fill(2차원, new int[3]) 후 [0][0]=7 → " + Arrays.deepToString(grid));

        // ⑥ Collections의 도구들
        List<Integer> list = new ArrayList<>(List.of(5, 1, 4, 1, 3));
        int freq = Collections.frequency(list, 1);
        boolean disjoint = Collections.disjoint(list, List.of(7, 8));
        Integer max = Collections.max(list);
        Collections.rotate(list, 2);
        String rotated = list.toString();
        Collections.swap(list, 0, 4);
        String swapped = list.toString();
        Collections.reverse(list);
        System.out.println("⑥ frequency(1)=" + freq + " disjoint=" + disjoint + " max=" + max + " / rotate(2) → " + rotated
                + " / swap(0,4) → " + swapped + " / reverse → " + list + " / nCopies(3,\"ab\") → " + String.join("", Collections.nCopies(3, "ab")));

        // ⑦ Arrays의 도구들
        int[][] deep1 = {{1, 2}, {3}}, deep2 = {{1, 2}, {3}};
        int[] a = {1, 2, 3, 4}, b = {1, 2, 9, 4};
        int[] squares = new int[5];
        Arrays.setAll(squares, i -> i * i);
        System.out.println("⑦ toString " + Arrays.toString(deep1).substring(0, 3) + "… vs deepToString " + Arrays.deepToString(deep1)
                + " / equals(2차원)=" + Arrays.equals(deep1, deep2) + " deepEquals=" + Arrays.deepEquals(deep1, deep2)
                + " / mismatch=" + Arrays.mismatch(a, b) + " compare=" + Arrays.compare(a, b)
                + " / copyOfRange(a,1,3)=" + Arrays.toString(Arrays.copyOfRange(a, 1, 3)) + " / setAll(i*i)=" + Arrays.toString(squares));

        // ⑧ 리스트로 바꾸는 여러 길
        Integer[] boxed = {3, 1, 2};
        List<Integer> l1 = Arrays.asList(boxed);                 // 크기 고정, 배열과 연결
        List<Integer> l2 = new ArrayList<>(Arrays.asList(boxed)); // 독립, 크기 변경 가능
        List<Integer> l3 = List.of(boxed);                      // 독립, 불변
        boxed[0] = 99;
        List<Integer> l4 = new ArrayList<>();
        Collections.addAll(l4, 7, 8, 9);
        System.out.println("⑧ 배열 0번을 99로 바꾼 뒤: asList " + l1 + " · new ArrayList(asList) " + l2 + " · List.of(배열) " + l3 + " / Collections.addAll → " + l4);
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}

import java.util.*;

/** 향상된 for문의 정체: 컬렉션은 Iterator 루프로, 배열은 인덱스 루프로 바뀐다 (javap -c로 확인) */
public class ForEach {
    static int sumList(List<Integer> list) {
        int sum = 0;
        for (int x : list) sum += x;          // → Iterator<Integer> it = list.iterator(); while (it.hasNext()) { int x = it.next(); … }
        return sum;
    }
    static int sumArray(int[] arr) {
        int sum = 0;
        for (int x : arr) sum += x;           // → for (int i = 0; i < arr.length; i++) { int x = arr[i]; … }
        return sum;
    }
    public static void main(String[] args) {
        System.out.println(sumList(List.of(1, 2, 3)) + " " + sumArray(new int[]{4, 5, 6}));
    }
}

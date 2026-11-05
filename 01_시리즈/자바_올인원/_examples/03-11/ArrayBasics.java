/**
 * 03-11 실습 — 배열 기초
 *   java ArrayBasics.java
 */
import java.util.Arrays;

public class ArrayBasics {
    public static void main(String[] args) {
        int[] scores = new int[3];                 // 기본값 0으로 채워져요
        System.out.println("new int[3]     → " + Arrays.toString(scores) + ", length = " + scores.length);
        scores[1] = 80;
        System.out.println("scores[1] = 80 → " + Arrays.toString(scores));

        String[] names = new String[2];            // 참조형 배열의 기본값은 null
        boolean[] flags = new boolean[2];
        double[] ds = new double[2];
        char[] cs = new char[2];
        System.out.println("String[2] → " + Arrays.toString(names) + ", boolean[2] → " + Arrays.toString(flags)
                + ", double[2] → " + Arrays.toString(ds) + ", char[2] 코드 → " + (int) cs[0]);

        int[] init = {90, 80, 70};                  // 선언과 동시에 초기화
        int[] later;
        later = new int[] {1, 2, 3};               // 선언 뒤에 만들 땐 new int[] 필요
        System.out.println("{90, 80, 70} → " + Arrays.toString(init) + ", later → " + Arrays.toString(later));

        // 배열 변수에는 위치(참조)가 들어 있어요
        System.out.println("println(init) → " + init + "   ← 내용이 아니라 '타입@해시'");
        int[] copy = init;                         // 참조 복사 = 같은 배열을 함께 가리킴
        copy[0] = 99;
        System.out.println("copy[0] = 99 후 init → " + Arrays.toString(init) + ", init == copy → " + (init == copy));
        int[] real = init.clone();                 // 진짜 복사
        real[0] = 1;
        System.out.println("clone 후 real[0] = 1 → init " + Arrays.toString(init) + ", real " + Arrays.toString(real));

        // 범위 밖 접근
        try {
            System.out.println(init[3]);
        } catch (ArrayIndexOutOfBoundsException e) {
            System.out.println("init[3] → " + e.getMessage());
        }
        try {
            int[] neg = new int[-1];
        } catch (NegativeArraySizeException e) {
            System.out.println("new int[-1] → NegativeArraySizeException: " + e.getMessage());
        }

        // null 원소
        try {
            System.out.println(names[0].length());
        } catch (NullPointerException e) {
            System.out.println("names[0].length() → " + e.getMessage());
        }

        // 배열은 공변: String[]을 Object[]로 볼 수 있지만…
        Object[] objs = new String[2];
        try {
            objs[0] = 42;                           // 컴파일은 되지만
        } catch (ArrayStoreException e) {
            System.out.println("Object[] objs = new String[2]; objs[0] = 42 → ArrayStoreException: " + e.getMessage());
        }

        // 거대한 배열
        try {
            long[] huge = new long[Integer.MAX_VALUE];
        } catch (OutOfMemoryError e) {
            System.out.println("new long[Integer.MAX_VALUE] → OutOfMemoryError: " + e.getMessage());
        }
    }
}

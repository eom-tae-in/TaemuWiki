/**
 * 03-13 실습 — 메서드 정의·호출·반환
 *   java Methods.java
 */
public class Methods {
    // 반환 타입  이름     매개변수 목록
    static int    add(int a, int b) {
        return a + b;                         // 값을 돌려주고 메서드를 끝내요
    }

    static double average(int[] values) {
        if (values.length == 0) {
            return 0.0;                       // 이른 반환(가드 절)
        }
        int sum = 0;
        for (int v : values) sum += v;
        return (double) sum / values.length;
    }

    static void printLine(String title, int width) {   // void: 돌려줄 값이 없음
        System.out.println("── " + title + " " + "─".repeat(Math.max(0, width - title.length())));
    }

    record MinMax(int min, int max) {}       // 값 두 개를 한 번에 돌려주고 싶을 때
    static MinMax minMax(int[] values) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int v : values) { min = Math.min(min, v); max = Math.max(max, v); }
        return new MinMax(min, max);
    }

    public static void main(String[] args) {
        printLine("메서드", 20);
        int total = add(3, 4);                // 인자 3, 4 → 매개변수 a, b
        System.out.println("add(3, 4) = " + total);
        System.out.println("add(add(1, 2), 10) = " + add(add(1, 2), 10));   // 반환값을 바로 인자로
        int[] scores = {90, 75, 88};
        System.out.println("average = " + average(scores) + ", 빈 배열 average = " + average(new int[0]));
        MinMax mm = minMax(scores);
        System.out.println("minMax = " + mm + " → min " + mm.min() + ", max " + mm.max());
        add(1, 1);                            // 반환값을 안 써도 컴파일돼요(버려짐)
    }
}

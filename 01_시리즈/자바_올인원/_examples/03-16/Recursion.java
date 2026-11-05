/**
 * 03-16 실습 — 재귀와 호출 스택
 *   java Recursion.java
 *   java -Xss256k Recursion.java   /   java -Xss4m Recursion.java   (스택 크기를 바꿔 보기)
 */
import java.util.*;

public class Recursion {
    static int factorial(int n) {
        if (n <= 1) return 1;                // 기저 조건: 더 이상 부르지 않음
        return n * factorial(n - 1);         // 재귀 호출: 문제를 한 칸 작게
    }

    static long calls = 0;
    static long fib(int n) { calls++; return n < 2 ? n : fib(n - 1) + fib(n - 2); }

    static long[] memo = new long[100];
    static long fibMemo(int n) {
        calls++;
        if (n < 2) return n;
        if (memo[n] != 0) return memo[n];
        return memo[n] = fibMemo(n - 1) + fibMemo(n - 2);
    }

    static int depth = 0;
    static void dive() { depth++; dive(); }              // 기저 조건이 없는 재귀

    static void diveFat() {                              // 지역 변수가 많은 재귀(프레임이 큼)
        long a = depth, b = a + 1, c = b + 1, d = c + 1, e = d + 1, f = e + 1, g = f + 1, h = g + 1;
        depth++;
        diveFat();
        if (a + b + c + d + e + f + g + h == 0) System.out.print("");
    }

    static long sumTail(long n, long acc) {               // 꼬리 재귀(마지막 동작이 재귀 호출)
        if (n == 0) return acc;
        return sumTail(n - 1, acc + n);
    }

    public static void main(String[] args) {
        System.out.println("factorial(5) = " + factorial(5));

        calls = 0;
        long t0 = System.nanoTime();
        long f = fib(35);
        System.out.printf("fib(35) = %d, 호출 %,d번, %d ms%n", f, calls, (System.nanoTime() - t0) / 1_000_000);
        calls = 0;
        System.out.printf("fibMemo(35) = %d, 호출 %,d번%n", fibMemo(35), calls);

        try { dive(); } catch (StackOverflowError e) {
            System.out.printf("dive(): StackOverflowError — 깊이 약 %,d%n", depth);
        }
        depth = 0;
        try { diveFat(); } catch (StackOverflowError e) {
            System.out.printf("diveFat(): StackOverflowError — 깊이 약 %,d (프레임이 크면 더 얕게)%n", depth);
        }
        try {
            System.out.println("sumTail(1_000_000) = " + sumTail(1_000_000, 0));
        } catch (StackOverflowError e) {
            System.out.println("sumTail(1_000_000): StackOverflowError — 꼬리 재귀도 최적화되지 않아요");
        }

        // 재귀를 반복 + 명시적 스택으로
        Deque<Integer> stack = new ArrayDeque<>();
        long total = 0;
        stack.push(1_000_000);
        while (!stack.isEmpty()) {
            int n = stack.pop();
            total += n;
            if (n > 1) stack.push(n - 1);
        }
        System.out.println("명시적 스택으로 1..1,000,000 합 = " + total);
    }
}

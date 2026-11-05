import java.util.*;

/** 13-05 퀴즈 2 확인: 두 스레드가 x++(읽기 → 쓰기)를 두 번씩 할 때 가능한 모든 최종값 */
public class Quiz {
    static final Map<Integer, Integer> finals = new TreeMap<>();

    public static void main(String[] args) {
        explore(0, 0, 0, 0, 0, 0);
        System.out.println("가능한 실행 순서 " + finals.values().stream().mapToInt(Integer::intValue).sum() + "가지 → 최종 x 분포 " + finals);
    }

    /** a, b: 각 스레드가 마친 단계 수(0~4, 짝수 단계=읽기, 홀수=쓰기), ra/rb: 각 스레드가 읽어 둔 값 */
    static void explore(int x, int a, int b, int ra, int rb, int depth) {
        if (a == 4 && b == 4) { finals.merge(x, 1, Integer::sum); return; }
        if (a < 4) { if (a % 2 == 0) explore(x, a + 1, b, x, rb, depth + 1); else explore(ra + 1, a + 1, b, ra, rb, depth + 1); }
        if (b < 4) { if (b % 2 == 0) explore(x, a, b + 1, ra, x, depth + 1); else explore(rb + 1, a, b + 1, ra, rb, depth + 1); }
    }
}

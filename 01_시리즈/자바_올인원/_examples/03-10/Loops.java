/**
 * 03-10 실습 — 반복문의 모양과 함정
 *   java Loops.java
 */
import java.util.*;

public class Loops {
    public static void main(String[] args) {
        // 1) for, while, do-while
        for (int i = 0; i < 3; i++) System.out.print("for" + i + " ");
        int n = 0;
        while (n < 3) { System.out.print("while" + n + " "); n++; }
        int m = 10;
        do { System.out.print("do-while(" + m + ") "); } while (m < 3);   // 조건이 거짓이어도 한 번은
        System.out.println();

        // 2) 두 변수를 함께: 양 끝에서 가운데로
        char[] word = "level".toCharArray();
        boolean palindrome = true;
        for (int i = 0, j = word.length - 1; i < j; i++, j--) {
            if (word[i] != word[j]) { palindrome = false; break; }
        }
        System.out.println("level은 회문? " + palindrome);

        // 3) 향상된 for: 변수는 원소의 '복사본'
        int[] scores = {70, 80, 90};
        for (int s : scores) s += 10;                 // 배열은 그대로!
        System.out.println("향상된 for로 +10 후: " + Arrays.toString(scores));
        for (int i = 0; i < scores.length; i++) scores[i] += 10;
        System.out.println("인덱스 for로 +10 후: " + Arrays.toString(scores));

        // 4) 레이블 break / continue
        int[][] grid = { {1, 2, 3}, {4, -1, 6}, {7, 8, 9} };
        outer:
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                if (grid[r][c] < 0) {
                    System.out.println("음수 발견: [" + r + "][" + c + "] → 바깥 반복까지 탈출");
                    break outer;
                }
            }
        }
        StringBuilder odd = new StringBuilder();
        for (int i = 1; i <= 10; i++) {
            if (i % 2 == 0) continue;                  // 짝수는 건너뛰기
            odd.append(i).append(' ');
        }
        System.out.println("continue로 홀수만: " + odd);

        // 5) 끝나지 않는 반복의 함정 (안전장치로 횟수를 세요)
        int guard = 0;
        for (byte b = 0; b < 200; b++) { if (++guard > 1000) break; }   // byte는 127 다음 -128
        System.out.println("byte < 200 반복: 1000번 넘게 돌아서 강제 종료? " + (guard > 1000));
        guard = 0;
        for (double x = 0; x != 1.0; x += 0.1) { if (++guard > 1000) break; }  // 0.1 열 번 ≠ 1.0
        System.out.println("x != 1.0 반복: 강제 종료? " + (guard > 1000));

        // 6) 반복 중에 컬렉션을 고치면
        List<String> names = new ArrayList<>(List.of("가", "나", "다", "라"));
        try {
            for (String s : names) if (s.equals("나")) names.remove(s);
        } catch (ConcurrentModificationException e) {
            System.out.println("향상된 for 안에서 remove → " + e.getClass().getSimpleName());
        }
        names = new ArrayList<>(List.of("가", "나", "다", "라"));
        names.removeIf(s -> s.equals("나"));
        System.out.println("removeIf로 안전하게: " + names);

        // 7) 더 무서운 경우: 끝에서 두 번째를 지우면 예외도 없이 마지막을 건너뛰어요
        names = new ArrayList<>(List.of("가", "나", "다", "라"));
        List<String> seen = new ArrayList<>();
        for (String s : names) { seen.add(s); if (s.equals("다")) names.remove(s); }
        System.out.println("본 것: " + seen + ", 남은 것: " + names + "  ← '라'를 보지도 않았어요");
    }
}

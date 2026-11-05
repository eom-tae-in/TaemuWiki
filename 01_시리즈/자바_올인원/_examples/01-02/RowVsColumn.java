/**
 * 01-02 실습 1 — 같은 덧셈, 다른 순서
 * 4096 × 4096 int 배열(약 64MB)의 모든 칸을 더해요.
 * 한 번은 행 방향(옆으로), 한 번은 열 방향(아래로) 순서로요.
 * 더하는 횟수는 똑같이 16,777,216번이에요.
 *
 * 실행: java RowVsColumn.java
 */
public class RowVsColumn {
    static final int N = 4096;

    // 행 방향: grid[0][0], grid[0][1], grid[0][2] ... (메모리에 놓인 순서대로)
    static long sumByRow(int[][] grid) {
        long sum = 0;
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                sum += grid[r][c];
        return sum;
    }

    // 열 방향: grid[0][0], grid[1][0], grid[2][0] ... (매번 다른 행으로 점프)
    static long sumByColumn(int[][] grid) {
        long sum = 0;
        for (int c = 0; c < N; c++)
            for (int r = 0; r < N; r++)
                sum += grid[r][c];
        return sum;
    }

    public static void main(String[] args) {
        int[][] grid = new int[N][N];
        for (int r = 0; r < N; r++)
            for (int c = 0; c < N; c++)
                grid[r][c] = (r + c) & 7;

        // 처음 몇 번은 JIT이 코드를 최적화하는 중이라 버리고, 마지막 결과만 봐요
        for (int round = 1; round <= 5; round++) {
            long t0 = System.nanoTime();
            long a = sumByRow(grid);
            long t1 = System.nanoTime();
            long b = sumByColumn(grid);
            long t2 = System.nanoTime();
            if (round >= 3) {
                System.out.printf("%d회차  행 방향 %4d ms  |  열 방향 %4d ms  |  %.1f배  (합계 %d, %d)%n",
                        round, (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000,
                        (double) (t2 - t1) / (t1 - t0), a, b);
            }
        }
    }
}

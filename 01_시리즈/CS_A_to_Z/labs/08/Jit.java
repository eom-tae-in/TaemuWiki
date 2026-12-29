/** 같은 계산을 되풀이하면 점점 빨라져요. 처음에는 해석하고, 자주 쓰는 것은 기계어로 바꾸기 때문이에요. */
public class Jit {
    static int check(int i) { return (i * 31 + 7) % 1000 < 3 ? 1 : 0; }
    static int sink;

    public static void main(String[] args) {
        for (int round = 1; round <= 1000; round++) {
            long t = System.nanoTime();
            int hit = 0;
            for (int i = 0; i < 2_000; i++) hit += check(i);
            sink += hit;
            long ns = System.nanoTime() - t;
            if (round == 1 || round == 10 || round == 100 || round == 300 || round == 1000)
                System.out.printf("  %4d번째 묶음  한 번에 %6.1f ns%n", round, ns / 2_000.0);
        }
    }
}

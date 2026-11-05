/**
 * 03-18 실습 — 입력·출력 방법별 속도 비교
 *   python3 -c "import random; print(1000000); print(' '.join(str(random.randint(1,10**9)) for _ in range(1000000)))" > nums.txt
 *   javac -d out FastIO.java
 *   java -cp out FastIO scanner  < nums.txt
 *   java -cp out FastIO buffered < nums.txt
 *   java -cp out FastIO println  > /dev/null      (출력 시간은 stderr로 찍혀요)
 *   java -cp out FastIO builder  > /dev/null
 *   java -cp out FastIO writer   > /dev/null
 */
import java.io.*;
import java.util.*;

public class FastIO {
    public static void main(String[] args) throws IOException {
        String mode = args[0];
        long t0 = System.nanoTime();
        long sum = 0;
        switch (mode) {
            case "scanner" -> {
                Scanner sc = new Scanner(System.in);
                int n = sc.nextInt();
                for (int i = 0; i < n; i++) sum += sc.nextInt();
            }
            case "buffered" -> {
                BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
                int n = Integer.parseInt(br.readLine().trim());
                StringTokenizer st = new StringTokenizer(br.readLine());
                for (int i = 0; i < n; i++) sum += Integer.parseInt(st.nextToken());
            }
            case "println" -> { for (int i = 0; i < 1_000_000; i++) System.out.println(i); }
            case "builder" -> {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < 1_000_000; i++) sb.append(i).append('\n');
                System.out.print(sb);
            }
            case "writer" -> {
                BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(System.out));
                for (int i = 0; i < 1_000_000; i++) { bw.write(Integer.toString(i)); bw.newLine(); }
                bw.flush();
            }
        }
        System.out.flush();
        System.err.printf("%-8s %5d ms%s%n", mode, (System.nanoTime() - t0) / 1_000_000, sum > 0 ? "  (합 " + sum + ")" : "");
    }
}

/**
 * 03-18 실습 — 출력 서식과 입력의 함정
 *   printf '3\n태인\n' | java ConsoleIO.java
 */
import java.util.*;

public class ConsoleIO {
    public static void main(String[] args) {
        // 1) 출력 서식
        System.out.printf("[%d] [%5d] [%-5d] [%05d] [%,d]%n", 42, 42, 42, 42, 1234567);
        System.out.printf("[%f] [%.2f] [%10.3f] [%e]%n", Math.PI, Math.PI, Math.PI, 12345.678);
        System.out.printf("[%s] [%10s] [%-10s] [%c] [%b] [%x] [%X] [%o] [%%]%n", "자바", "java", "java", 'A', true, 255, 255, 8);
        String msg = "%s님 점수는 %d점".formatted("태인", 95);         // 15+
        System.out.println(msg);
        System.err.println("이 줄은 표준 오류(stderr)로 가요");

        // 2) nextInt 다음 nextLine의 함정
        Scanner sc = new Scanner(System.in);
        int count = sc.nextInt();            // "3"만 읽고 줄바꿈은 남겨 둬요
        String rest = sc.nextLine();         // 남은 "" (빈 줄)을 읽어 버려요!
        String name = sc.nextLine();         // 이제야 "태인"
        System.out.println("count = " + count + ", rest = [" + rest + "], name = [" + name + "]");
    }
}

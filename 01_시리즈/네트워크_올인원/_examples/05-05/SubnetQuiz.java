import java.util.Random;
import java.util.Scanner;

/** 서브넷 문제를 무작위로 내고 채점해요. 끝내려면 빈 줄을 입력하세요. */
public class SubnetQuiz {
    public static void main(String[] args) {
        Random random = args.length > 0 ? new Random(Long.parseLong(args[0])) : new Random();
        Scanner in = new Scanner(System.in);
        int right = 0, total = 0;
        while (true) {
            int prefix = 16 + random.nextInt(15);                    // /16 ~ /30
            int ip = (10 << 24) | random.nextInt(1 << 24);
            int mask = -1 << (32 - prefix), network = ip & mask, last = network | ~mask;
            String question, answer;
            switch (random.nextInt(4)) {
                case 0 -> { question = format(ip) + "/" + prefix + "의 네트워크 주소는?"; answer = format(network); }
                case 1 -> { question = format(ip) + "/" + prefix + "의 브로드캐스트 주소는?"; answer = format(last); }
                case 2 -> { question = "/" + prefix + "의 서브넷 마스크는?"; answer = format(mask); }
                default -> { question = "/" + prefix + "에서 장비에 줄 수 있는 주소는 몇 개?"; answer = String.valueOf((1 << (32 - prefix)) - 2); }
            }
            System.out.print(question + " ");
            if (!in.hasNextLine()) break;
            String line = in.nextLine().trim().replace(",", "");
            if (line.isEmpty()) break;
            total++;
            if (line.equals(answer)) { right++; System.out.println("  맞아요"); }
            else System.out.println("  정답은 " + answer);
        }
        System.out.printf("%n%d문제 가운데 %d개 맞았어요%n", total, right);
    }

    static String format(int v) { return (v >>> 24) + "." + (v >>> 16 & 255) + "." + (v >>> 8 & 255) + "." + (v & 255); }
}

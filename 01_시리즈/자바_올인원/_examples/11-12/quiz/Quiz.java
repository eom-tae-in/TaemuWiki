import java.util.stream.*;

/** 11-12 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        System.out.print("퀴즈 1: ");
        Stream.of(3, 1, 2).peek(x -> System.out.print("a" + x + " ")).sorted().peek(x -> System.out.print("b" + x + " ")).findFirst();
        System.out.println();
        int[] taken = {0};
        int sum = IntStream.range(0, 100).peek(x -> taken[0]++).filter(x -> x % 10 == 9).map(x -> x * 2).limit(3).sum();
        System.out.println("🔮: 꺼낸 원소 " + taken[0] + "개, 합 " + sum);
    }
}

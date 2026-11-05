import java.util.stream.*;

/** 11-14 퀴즈 1·2 확인용 (퀴즈 2의 A·D는 컴파일 오류라 errors/P1, 11-10 errors/S3에서 확인) */
public class Quiz {
    public static void main(String[] args) {
        System.out.println("퀴즈 1: " + IntStream.of(3, 1, 2).average().getAsDouble() + " " + IntStream.of(7, 8).map(x -> x / 2).sum());
        var b = IntStream.range(0, 3).boxed().toList();          // B
        int m = IntStream.of(1, 2).max().getAsInt();            // C
        System.out.println("퀴즈 2: B " + b + " · C " + m);
    }
}

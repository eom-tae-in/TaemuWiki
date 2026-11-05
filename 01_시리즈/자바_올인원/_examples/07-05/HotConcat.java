/** 반복문 밖의 평범한 + 는 어떤 방식이 빠를까? (대략적 비교, JMH 아님)
 *   javac -d out HotConcat.java                       → invokedynamic (9+ 기본)
 *   javac -XDstringConcat=inline -d out2 HotConcat.java → 예전 StringBuilder 방식 */
public class HotConcat {
    static String line(int id, String name, double score) {
        return "id=" + id + ", name=" + name + ", score=" + score;
    }
    public static void main(String[] args) {
        String[] names = {"taein", "minji", "jun"};
        long sink = 0;
        for (int round = 1; round <= 5; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < 3_000_000; i++) sink += line(i, names[i % 3], i * 0.5).length();
            System.out.printf("%d회차 %,5d ms%n", round, (System.nanoTime() - t0) / 1_000_000);
        }
        System.out.println(sink);
    }
}

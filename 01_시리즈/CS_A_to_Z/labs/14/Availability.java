/** 차례로 모두 성공해야 하는 부품과, 하나만 살아도 되는 부품의 가용성을 계산해요. 서로 독립으로 고장 난다는 가정이에요. */
public class Availability {
    static void show(String name, double a) {
        System.out.printf("%-38s %.4f%%   30일 중 %6.2f분 멈춤%n", name, a * 100, (1 - a) * 30 * 24 * 60);
    }
    public static void main(String[] args) {
        double s = 0.999;
        show("서비스 하나 (99.9%)", s);
        show("승인이 다른 셋을 차례로 부름", Math.pow(s, 4));
        show("승인이 다른 아홉을 차례로 부름", Math.pow(s, 10));
        show("같은 서비스를 두 대, 하나만 살면 됨", 1 - (1 - s) * (1 - s));
        show("위와 같지만 DB 하나(99.9%)를 함께 씀", (1 - (1 - s) * (1 - s)) * s);
    }
}

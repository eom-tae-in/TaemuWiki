/**
 * 휴대전화의 무선 장치가 켜져 있는 시간을 계산해요.
 * 숫자는 Android 문서가 3G의 예로 든 값(전송 뒤 5초 최대 전력, 그다음 12초 낮은 전력)이에요. LTE와 5G에서는 달라요.
 */
public class RadioTime {
    static final double TAIL_FULL = 5, TAIL_LOW = 12;

    public static void main(String[] args) {
        show("20초마다 1초씩 (1분에 3번)", 20, 1);
        show("60초마다 3초씩 (1분에 1번)", 60, 3);
        show("300초마다 5초씩 (5분에 1번)", 300, 5);
    }

    static void show(String name, double period, double transfer) {
        double full = Math.min(period, transfer + TAIL_FULL);
        double low = Math.min(period - full, TAIL_LOW);
        System.out.printf("%-26s 1시간 중 최대 전력 %5.1f분, 낮은 전력 %5.1f분, 대기 %5.1f분%n",
                name, 60 * full / period, 60 * low / period, 60 * (period - full - low) / period);
    }
}

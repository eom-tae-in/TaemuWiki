/**
 * 05-01 실습 — int 상수로 "종류"를 표현할 때의 문제
 *   java IntConstants.java
 */
public class IntConstants {
    static final int APPLE_FUJI = 0, APPLE_PIPPIN = 1;
    static final int ORANGE_NAVEL = 0, ORANGE_BLOOD = 1;
    static final int ORDER_PAID = 1, ORDER_SHIPPED = 2;

    static int applePrice(int apple) { return apple == APPLE_FUJI ? 1000 : 1200; }

    public static void main(String[] args) {
        System.out.println("applePrice(ORANGE_NAVEL) = " + applePrice(ORANGE_NAVEL) + "   ← 오렌지를 넣어도 컴파일·실행 OK");
        System.out.println("APPLE_FUJI == ORANGE_NAVEL → " + (APPLE_FUJI == ORANGE_NAVEL) + "   ← 사과와 오렌지가 같다?");
        System.out.println("주문 상태 출력: " + ORDER_SHIPPED + "   ← 로그엔 숫자만");
        int status = 42;                                   // 존재하지 않는 상태도 그냥 들어감
        System.out.println("status = 42 도 허용 → " + status);
    }
}

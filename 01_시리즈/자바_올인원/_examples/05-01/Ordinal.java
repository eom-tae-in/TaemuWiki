import java.util.*;
/**
 * 05-01 실습 — ordinal을 저장하면 생기는 일: 중간에 상수를 끼워 넣으면 옛 데이터의 뜻이 바뀐다
 *   java Ordinal.java
 */
public class Ordinal {
    enum StatusV1 { ORDERED, PAID, SHIPPED }
    enum StatusV2 { ORDERED, PAYMENT_PENDING, PAID, SHIPPED }    // 새 상태를 "중간에" 추가

    public static void main(String[] args) {
        int savedByV1 = StatusV1.PAID.ordinal();                  // DB에 1 저장
        String savedName = StatusV1.PAID.name();                  // DB에 "PAID" 저장
        System.out.println("V1에서 PAID 저장: ordinal=" + savedByV1 + ", name=" + savedName);
        System.out.println("V2가 ordinal로 읽음 → " + StatusV2.values()[savedByV1] + "   ← 결제 완료가 결제 대기로!");
        System.out.println("V2가 name으로 읽음   → " + StatusV2.valueOf(savedName));
    }
}

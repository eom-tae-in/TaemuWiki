import java.util.*;

/** 냄새 둘: 기능 편애(feature envy)와 산탄총 수술(shotgun surgery). 고치기 전과 뒤의 결과가 같은지 확인 */
public class SmellDemo {
    // ── 기능 편애: Shipping의 메서드가 자기 것은 안 쓰고 Address의 속만 꺼내 쓴다
    record Address(String city, String zip, boolean island) {
        boolean remote() { return island || zip.startsWith("63"); }          // 고친 뒤: 데이터 옆으로 옮긴 메서드
    }
    static class ShippingBefore {
        int fee(Address a) { return a.island() || a.zip().startsWith("63") ? 6_000 : 3_000; }
    }
    static class ShippingAfter {
        int fee(Address a) { return a.remote() ? 6_000 : 3_000; }
    }

    // ── 산탄총 수술: 새 결제 수단 하나를 더하려면 세 군데의 switch를 모두 고쳐야 한다
    static String nameBefore(String m)  { return switch (m) { case "CARD" -> "카드"; case "BANK" -> "계좌이체"; default -> "?"; }; }
    static int feeBefore(String m)      { return switch (m) { case "CARD" -> 25;    case "BANK" -> 5;          default -> 0; }; }
    static int refundBefore(String m)   { return switch (m) { case "CARD" -> 3;     case "BANK" -> 1;          default -> 0; }; }

    enum Method {                                                            // 고친 뒤: 한 줄에 모인다
        CARD("카드", 25, 3), BANK("계좌이체", 5, 1), POINT("포인트", 0, 0);
        final String label; final int feePerMille, refundDays;
        Method(String l, int f, int r) { label = l; feePerMille = f; refundDays = r; }
    }

    public static void main(String[] args) {
        List<Address> as = List.of(new Address("서울", "04524", false), new Address("제주", "63122", false), new Address("울릉", "40221", true));
        var before = new ShippingBefore(); var after = new ShippingAfter();
        for (Address a : as) System.out.println(a.city() + " 배송비 " + before.fee(a) + " → " + after.fee(a));
        for (String m : List.of("CARD", "BANK")) {
            Method e = Method.valueOf(m);
            boolean same = nameBefore(m).equals(e.label) && feeBefore(m) == e.feePerMille && refundBefore(m) == e.refundDays;
            System.out.println(m + " 이름·수수료·환불일이 같은가: " + same);
        }
        System.out.println("POINT 추가: 옛 코드 → 이름 \"" + nameBefore("POINT") + "\" (고칠 곳 3곳, 빠뜨려도 컴파일됨) / 새 코드 → \"" + Method.POINT.label + "\" (한 줄)");
    }
}

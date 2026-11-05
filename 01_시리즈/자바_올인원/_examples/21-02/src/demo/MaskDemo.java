package demo;

import java.util.regex.*;

// 민감 정보: 레코드의 자동 toString, 마스킹 정규식의 한계
public class MaskDemo {
    record Login(String user, String password) { }
    record SafeLogin(String user, String password) {
        @Override public String toString() { return "SafeLogin[user=" + user + ", password=****]"; }
    }
    record Card(String number) { }

    static final Pattern CARD = Pattern.compile("\\b(\\d{4})[- ]?\\d{4}[- ]?\\d{4}[- ]?(\\d{4})\\b");
    static final Pattern EMAIL = Pattern.compile("([A-Za-z0-9._%+-])[A-Za-z0-9._%+-]*@([A-Za-z0-9.-]+)");
    static String mask(String s) { return EMAIL.matcher(CARD.matcher(s).replaceAll("$1-****-****-$2")).replaceAll("$1***@$2"); }

    public static void main(String[] a) {
        System.out.println("레코드 그대로:      " + new Login("kim", "s3cr3t!"));
        System.out.println("toString 덮어씀:    " + new SafeLogin("kim", "s3cr3t!"));
        String[] lines = {
                "결제 카드 4111-1111-1111-1111 승인",
                "결제 카드 4111111111111111 승인",
                "결제 카드 4111 1111 1111 1111 승인",
                "결제 카드 " + new Card("4111.1111.1111.1111") + " 승인",
                "가입 kim.taein@example.com 완료",
                "{\"card\":\"4111111111111111\",\"cvc\":\"123\"}" };
        for (String l : lines) System.out.printf("%-48s → %s%n", l, mask(l));
    }
}

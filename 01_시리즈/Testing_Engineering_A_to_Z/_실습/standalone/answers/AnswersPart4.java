import java.time.LocalDate;
import java.util.*;

/** 연습문제 12, 14, 15의 답을 실행으로 확인해요. java AnswersPart4.java */
public class AnswersPart4 {
    // ---- 12. 저장하지 않았는데 저장된 것처럼 보이는 메모리 저장소
    static class Member { String id; int points; Member(String id, int points) { this.id = id; this.points = points; } }
    interface Members { void save(Member m); Member find(String id); }
    static class SameObject implements Members {                     // 넣은 객체를 그대로 돌려줘요
        final Map<String, Member> rows = new HashMap<>();
        public void save(Member m) { rows.put(m.id, m); }
        public Member find(String id) { return rows.get(id); }
    }
    static class Copy implements Members {                           // DB처럼 값만 담고 새 객체로 돌려줘요
        final Map<String, Integer> rows = new HashMap<>();
        public void save(Member m) { rows.put(m.id, m.points); }
        public Member find(String id) { return new Member(id, rows.get(id)); }
    }
    static int addWithoutSave(Members members) {                     // save를 빠뜨린 코드
        members.save(new Member("U1", 100));
        members.find("U1").points += 50;
        return members.find("U1").points;
    }

    // ---- 14. 생일 쿠폰: 문자가 실패해도 쿠폰은 남아야 해요
    interface Coupons { void save(String member); }
    interface Sms { void send(String member); }
    static boolean issue(String member, LocalDate birthday, LocalDate today, Coupons coupons, Sms sms) {
        if (birthday.getMonth() != today.getMonth()) return false;
        coupons.save(member);
        try { sms.send(member); } catch (RuntimeException e) { System.out.println("   문자 실패를 적어 둬요: " + e.getMessage()); }
        return true;
    }

    // ---- 15. 배송비 글
    static String old(String to, int won)   { int fee = won > 30000 ? 0 : 3000; if (to.equals("제주")) fee += 3000; return to + " " + won + "원: " + fee + "원"; }
    static String fixed(String to, int won) { int fee = won >= 30000 ? 0 : 3000; if (to.equals("제주")) fee += 3000; return to + " " + won + "원: " + fee + "원"; }
    static String hasty(String to, int won) { int fee = won >= 30000 ? 0 : 3000; if (to.equals("제주") && won < 30000) fee += 3000; return to + " " + won + "원: " + fee + "원"; }

    public static void main(String[] args) {
        System.out.println("12. 같은 객체를 돌려주는 저장소 " + addWithoutSave(new SameObject()) + "점, 복사해 돌려주는 저장소 " + addWithoutSave(new Copy()) + "점");

        LocalDate birthday = LocalDate.of(1999, 7, 28);
        List<String> did = new ArrayList<>();
        System.out.println("14. 7월 31일 " + issue("U1", birthday, LocalDate.of(2026, 7, 31), did::add, m -> did.add("문자")) + " " + did);
        System.out.println("    8월 1일 " + issue("U1", birthday, LocalDate.of(2026, 8, 1), did::add, m -> {}));
        List<String> saved = new ArrayList<>();
        System.out.println("    문자 실패 " + issue("U1", birthday, LocalDate.of(2026, 7, 1), saved::add, m -> { throw new RuntimeException("통신사 응답 없음"); }) + " " + saved);

        for (String[] r : new String[][]{{"서울", "29999"}, {"서울", "30000"}, {"서울", "30001"}, {"제주", "29999"}, {"제주", "30000"}, {"제주", "30001"}}) {
            int won = Integer.parseInt(r[1]);
            System.out.printf("15. 옛 글 %-20s 바르게 고침 %-20s 급하게 고침 %s%n", old(r[0], won), fixed(r[0], won), hasty(r[0], won));
        }
    }
}

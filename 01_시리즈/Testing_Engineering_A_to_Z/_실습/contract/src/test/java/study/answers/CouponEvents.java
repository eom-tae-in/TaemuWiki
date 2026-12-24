package study.answers;

import java.util.*;

/** 연습문제 27. 주문 완료 이벤트 여섯 개로 첫 주문 쿠폰을 줘요. 어느 키를 보느냐에 따라 몇 장이 나갈까요? */
public class CouponEvents {
    record Event(String id, String order, String customer, int won) {}

    public static void main(String[] args) {
        var events = List.of(new Event("E1", "O1", "U1", 3000), new Event("E1", "O1", "U1", 3000), new Event("E2", "O1", "U1", 3000),
                new Event("E3", "O2", "U1", 3000), new Event("E4", "O3", "U2", 3000), new Event("E4", "O3", "U2", 30000));
        for (String how : List.of("이벤트 번호만", "이벤트 번호와 주문", "이벤트 번호와 고객")) {
            var inbox = new HashMap<String, Event>(); var given = new HashSet<String>();
            var told = new ArrayList<String>(); int coupons = 0;
            for (Event e : events) {
                Event before = inbox.putIfAbsent(e.id(), e);
                if (before != null) { told.add(before.equals(e) ? "같은 이벤트" : "충돌"); continue; }
                String work = how.endsWith("주문") ? e.order() : how.endsWith("고객") ? e.customer() : e.id();
                if (given.add(work)) { coupons++; told.add("줌"); } else told.add("이미 줌");
            }
            System.out.println(how + ": " + coupons + "장 " + told);
        }
    }
}

import java.util.*;
import java.util.concurrent.*;

/**
 * 손님 100명의 결제를 프로그램 하나 안에서 흉내 내요(네트워크는 안 써요). 열에 하나는 요청이, 다른 열에 하나는 답이 사라져요. "모름"을 어떻게 다루는지만 바꿔요.
 *   java Settle.java fail     모르면 실패로 봐요 (대여 안 함)
 *   java Settle.java ok       모르면 됐다고 봐요 (대여함)
 *   java Settle.java again    모르면 새 번호로 다시 결제해요
 *   java Settle.java look     물어보고, 없으면 같은 번호로 다시 부탁해요
 */
public class Settle {
    static final Map<String, String> paid = new ConcurrentHashMap<>();                 // 결제 서버의 장부: 결제 번호 → 손님
    static final Set<Integer> rented = ConcurrentHashMap.newKeySet();                  // 대여 장부

    public static void main(String[] a) throws Exception {
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) { for (int i = 0; i < 100; i++) { int who = i; pool.submit(() -> rent(who, a[0])); } }
        long only = java.util.stream.IntStream.range(0, 100).filter(i -> paid.containsValue(i + "") && !rented.contains(i)).count(), free = rented.stream().filter(i -> !paid.containsValue(i + "")).count(), twice = paid.size() - paid.values().stream().distinct().count();
        System.out.printf("%-6s 돈만 나감 %2d명, 공짜로 탐 %2d명, 두 번 나감 %2d명%n", a[0], only, free, twice);
    }
    static void rent(int who, String how) {
        String id = "order-" + who; Boolean ok = pay(id, who, 1);
        for (int t = 2; ok == null && t < 5; t++) switch (how) {
            case "fail" -> ok = false;
            case "ok" -> ok = true;
            case "again" -> ok = pay(id + "-" + t, who, t);
            case "look" -> ok = paid.containsKey(id) ? Boolean.TRUE : pay(id, who, t);  // 물어보기도 실패할 수 있지만 여러 번 물어도 돼요
        }
        if (ok == Boolean.TRUE) rented.add(who);
    }
    /** 결제 한 번. 됐으면 true, 모르면 null. 첫 시도만 사고가 나요 */
    static Boolean pay(String id, int who, int attempt) {
        if (attempt == 1 && who % 10 == 3) return null;                                // 요청이 사라짐: 결제 서버는 몰라요
        paid.put(id, who + "");                                                        // 결제 서버가 적었어요. 같은 번호면 한 줄이에요
        if (attempt == 1 && who % 10 == 7) return null;                                // 답이 사라짐: 손님 쪽만 몰라요
        return true;
    }
}

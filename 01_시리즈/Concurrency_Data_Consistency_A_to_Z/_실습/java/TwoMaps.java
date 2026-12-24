import java.util.*;
import java.util.concurrent.*;

/** 수신 기록과 원장을 스레드에 안전한 Map 둘에 나눠 담으면? 그 사이에 멈추면 200점이 사라져요. */
public class TwoMaps {
    static final Set<String> receipts = ConcurrentHashMap.newKeySet();
    static final Map<String, Integer> ledger = new ConcurrentHashMap<>();

    // #region accept
    static String accept(String event, String ride, boolean stop) {
        if (!receipts.add(event)) return "이미 받음";      // 저마다 안전해요
        if (stop) throw new IllegalStateException("여기서 멈춤");
        ledger.putIfAbsent(ride, 200);
        return "지급";
    }
    // #endregion

    public static void main(String[] args) {
        try { accept("E1", "R1", true); } catch (IllegalStateException e) { System.out.println("첫 배달: " + e.getMessage()); }
        System.out.println("다시 온 배달: " + accept("E1", "R1", false) + ", 원장 " + ledger);
        if (!ledger.isEmpty()) throw new AssertionError(ledger);
    }
}

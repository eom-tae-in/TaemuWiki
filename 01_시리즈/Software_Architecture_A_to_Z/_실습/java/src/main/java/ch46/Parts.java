package ch46;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;

/** 두 방식이 함께 부르는 일꾼들. 자물쇠의 대답은 대여 이름으로 정해 둬요. */
public class Parts {
    public final Set<String> held = new HashSet<>(), open = new HashSet<>(), deposit = new HashSet<>(); public final TreeMap<String, String> told = new TreeMap<>(); public int stats;
    public boolean hold(String id) { return held.add(id); }
    public void release(String id) { held.remove(id); }
    /** 거절이면 안 열려요. 조용하면 열렸는데 답이 사라져요. */
    public String open(String id) { if (id.contains("거절")) return "거절"; open.add(id); return id.contains("조용") ? "답 없음" : "열림"; }
    public String ask(String id) { return open.contains(id) ? "열림" : "거절"; }
    public boolean takeDeposit(String id) { return !id.contains("돈없음") && deposit.add(id); }
    public void refund(String id) { deposit.remove(id); }
    public void tell(String id, String text) { told.put(id, text); }
}

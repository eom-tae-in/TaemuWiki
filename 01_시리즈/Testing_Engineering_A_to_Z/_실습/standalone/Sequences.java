import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 사건의 순서를 짧은 것부터 모두 실행해서, 약속과 달라지는 가장 짧은 순서를 찾아요. java Sequences.java */
public class Sequences {
    record Approval(String id, String user, int version) {
        @Override public String toString() { return id + "·" + version; }
    }

    enum Bug { 없음, 재전송에_지금_승인을_돌려줌, 옛_승인으로도_반납됨 }

    /** 자전거 한 대. 확보하면 버전이 1 오르고, 반납해도 1 올라요. */
    static final class Bike {
        final Bug bug;
        String state = "AVAILABLE";
        int version = 7;
        final List<Approval> history = new ArrayList<>();
        private final Map<String, Approval> byKey = new HashMap<>();

        Bike(Bug bug) { this.bug = bug; }

        // #region hold
        String hold(String user, String key) {
            Approval before = byKey.get(user + key);
            if (before != null) {                             // 이미 성공한 요청의 재전송
                boolean mixUp = bug == Bug.재전송에_지금_승인을_돌려줌 && state.equals("HELD");
                return (mixUp ? last() : before).toString();
            }
            if (state.equals("HELD")) return "409";
            state = "HELD";
            version++;
            history.add(new Approval("R" + (history.size() + 1), user, version));
            byKey.put(user + key, last());
            return last().toString();
        }
        // #endregion

        // #region giveBack
        String giveBack(String user, String key) {
            Approval mine = byKey.get(user + key);
            if (mine == null || state.equals("AVAILABLE")) return "409";
            boolean current = mine.version() == version;       // 지금 유효한 승인인가?
            if (!current && bug != Bug.옛_승인으로도_반납됨) return "409";
            state = "AVAILABLE";
            version++;
            return "반납·" + version;
        }
        // #endregion

        private Approval last() { return history.get(history.size() - 1); }

        String look() { return state + "·" + version + " " + history; }
    }

    static final String[] EVENTS = {"U1 확보", "U2 확보", "U1 반납", "U2 반납"};

    static String fire(Bike b, int event) {
        String user = event % 2 == 0 ? "U1" : "U2", key = event % 2 == 0 ? "k1" : "k2";
        return event < 2 ? b.hold(user, key) : b.giveBack(user, key);
    }

    public static void main(String[] args) {
        for (Bug bug : new Bug[]{Bug.재전송에_지금_승인을_돌려줌, Bug.옛_승인으로도_반납됨}) {
            System.out.println("결함: " + bug.name().replace('_', ' '));
            boolean shown = false;
            for (int length = 1; length <= 6; length++) {
                int all = (int) Math.pow(EVENTS.length, length), found = 0, byState = 0;
                for (int code = 0; code < all; code++) {
                    Bike right = new Bike(Bug.없음), wrong = new Bike(bug);
                    StringBuilder log = new StringBuilder();
                    String a = "", b = "";
                    boolean differs = false;
                    for (int i = 0, c = code; i < length; i++, c /= EVENTS.length) {
                        int event = c % EVENTS.length;
                        a = fire(right, event); b = fire(wrong, event);
                        log.append(i == 0 ? "" : " → ").append(EVENTS[event]).append('=').append(b);
                        differs |= !a.equals(b);
                    }
                    if (!right.look().equals(wrong.look())) byState++;
                    if (!differs) continue;
                    found++;
                    if (!shown) {
                        shown = true;
                        System.out.println("  가장 짧은 반례: " + log + " (약속은 " + a + ")");
                        System.out.println("  그때의 마지막 상태: 약속 " + right.look() + " / 실제 " + wrong.look());
                    }
                }
                System.out.printf("  사건 %d개: 순서 %d가지 중 응답이 다른 것 %d, 마지막 상태만 봐도 다른 것 %d%n", length, all, found, byState);
            }
        }
    }
}

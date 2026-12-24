import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** 규칙 하나가 두 자료(자전거, 승인 기록)에 걸쳐 있을 때, 그 사이를 다른 스레드가 볼 수 있을까? */
public class TwoRows {
    // #region rule
    record Bike(String id, boolean held, int version) {}
    record Approval(String id, String bikeId, int heldVersion) {}

    /** 사용 불가인 자전거에는 지금 번호와 같은 승인이 정확히 한 건 있다. 어긴 것만 돌려줘요. */
    static List<String> violations(List<Bike> bikes, List<Approval> approvals) {
        var bad = new ArrayList<String>();
        for (var b : bikes) {
            long matching = approvals.stream()
                    .filter(a -> a.bikeId().equals(b.id())
                            && a.heldVersion() == b.version())
                    .count();
            if (b.held() && matching != 1)
                bad.add(b.id() + ": 사용 불가인데 승인이 " + matching + "건");
        }
        return bad;
    }
    // #endregion

    static Bike bike = new Bike("B17", false, 7);
    static final List<Approval> approvals = new ArrayList<>();
    static final Object lock = new Object();

    static void approve(String id, boolean guarded) {
        if (guarded) synchronized (lock) { twoSteps(id); }
        else twoSteps(id);
    }
    // #region steps
    static void twoSteps(String id) {
        synchronized (approvals) {                       // 자전거를 바꾸고
            bike = new Bike("B17", true, bike.version() + 1);
        }
        Thread.yield();                                  // 여기서 차례가 넘어갈 수 있어요
        synchronized (approvals) {                       // 승인을 적어요
            approvals.add(new Approval(id, "B17", bike.version()));
        }
    }
    // #endregion
    static List<String> look(boolean guarded) {
        if (guarded) synchronized (lock) { return copyAndCheck(); }
        return copyAndCheck();
    }
    static List<String> copyAndCheck() {
        synchronized (approvals) { return violations(List.of(bike), List.copyOf(approvals)); }
    }

    static String run(boolean guarded) throws Exception {
        bike = new Bike("B17", false, 7);
        approvals.clear();
        var done = new AtomicBoolean();
        int[] seen = {0, 0};
        String[] example = {""};
        var watcher = new Thread(() -> {
            while (!done.get()) {
                var bad = look(guarded);
                seen[0]++;
                if (!bad.isEmpty()) { seen[1]++; example[0] = bad.getFirst(); }
            }
        });
        watcher.start();
        for (int i = 1; i <= 2000; i++) approve("R" + i, guarded);
        done.set(true);
        watcher.join();
        return (seen[1] > 0 ? "깨진 모습이 보였어요 (" + example[0] + ")" : "깨진 모습이 한 번도 안 보였어요") + ", 끝난 뒤 " + (look(false).isEmpty() ? "정상" : "비정상");
    }

    public static void main(String[] args) throws Exception {
        System.out.println("두 걸음 사이를 볼 수 있을 때: " + run(false));
        System.out.println("두 걸음을 한 덩어리로 묶으면: " + run(true));

        // #region checkTheCheck
        // 검사가 정말 오류를 찾는지, 일부러 틀린 자료를 넣어 봐요
        var held = List.of(new Bike("B17", true, 8));
        System.out.println("승인 없음   → " + violations(held, List.of()));
        System.out.println("승인 두 건  → " + violations(held, List.of(new Approval("R1", "B17", 8), new Approval("R2", "B17", 8))));
        System.out.println("승인 한 건  → " + violations(held, List.of(new Approval("R1", "B17", 8))));
        // #endregion
    }
}

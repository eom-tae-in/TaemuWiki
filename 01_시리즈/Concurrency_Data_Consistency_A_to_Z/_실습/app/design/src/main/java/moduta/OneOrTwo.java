package moduta;

import java.util.*;

/** 같은 시험 열셋을 서버 한 대와 두 대에서. 무엇이 서버 안에만 있었는지 드러나요. */
class OneOrTwo {
    static final int REPEAT = 3;
    public static void main(String[] args) throws Exception {
        for (var db : Service.DBS.entrySet()) {
            System.out.println("[" + db.getValue() + "] 시험 " + Contract.CASES.size() + "가지를 " + REPEAT + "번씩, 다투는 요청은 둘 다 쓰기 직전까지 온 뒤에");
            for (var d : Design.NAMES.entrySet()) {
                var said = new ArrayList<String>();
                for (int servers = 1; servers <= 2; servers++) try (var s = new Design(db.getKey(), d.getKey(), servers)) {
                    var failed = failures(s); said.add((Contract.CASES.size() - failed.size()) + "개 통과" + (failed.isEmpty() ? "" : ", 실패 " + String.join(", ", failed)));
                    if (failed.isEmpty() == (d.getKey().equals("local-lock") && servers == 2)) throw new AssertionError(d + " " + servers + "대 " + failed);
                }
                System.out.printf("  %s | 한 대: %s | 두 대: %s%n", d.getValue(), said.get(0), said.get(1));
            }
        }
    }
    static List<String> failures(Design s) throws Exception {
        var failed = new ArrayList<String>();
        for (var c : Contract.CASES.entrySet()) for (int i = 0; i < REPEAT; i++) {
            s.reset(); BeforeUpdate.then = BeforeUpdate.meet(2, 150);
            try { c.getValue().run(s); if (s.problems() != 0) throw new AssertionError("검사 SQL이 찾음"); check(s); }
            catch (Exception | AssertionError e) { failed.add(c.getKey()); if (System.getenv("WHY") != null) System.out.println(c.getKey() + ": " + e.getMessage()); break; }
        }
        return failed;
    }
    /** 고른 설계는 승인마다 자물쇠 명령이 꼭 하나 있어야 해요. */
    static void check(Design s) {
        boolean adopted = "adopted".equals(s.app.getEnvironment().getProperty("moduta.approver")); if (!adopted) return;
        int jobs = s.jdbc.sql("SELECT COUNT(*) FROM unlock_job j JOIN approval a ON a.tenant_id = j.tenant_id AND a.approval_id = j.approval_id").query(Integer.class).single();
        if (jobs != s.approvals()) throw new AssertionError("승인 " + s.approvals() + "건, 자물쇠 명령 " + jobs + "건");
    }
}

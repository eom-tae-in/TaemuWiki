package ch45;

import lab.*;
import org.springframework.transaction.support.*;

import static ch45.Street.*;
import static lab.Lab.*;

/** 원본의 답이 두 자리에서 사라져요. 앱이 보기에는 똑같은데, 하나는 됐고 하나는 안 됐어요. */
public class LostCommit {
    public static void main(String[] args) throws Exception {
        for (boolean atCommit : new boolean[]{false, true})
            try (var st = new Street("rd45c"); var road = new Relay(Db.port(), 0)) {
                int port = st.server("spring.datasource.url=" + st.db.url.replaceFirst(":\\d+/", ":" + road.port() + "/") + "&connectTimeout=300&socketTimeout=250", "spring.datasource.hikari.connection-timeout=250", "spring.datasource.hikari.validation-timeout=250", "spring.datasource.hikari.connection-test-query=SELECT 1");
                approve(port, "A", "U2", "k0", "B18");                                            // 첫 요청의 준비 시간을 빼려고 한 번
                Names.ready = () -> {
                    Names.ready = () -> { };                                                    // 한 번만
                    if (!atCommit) { road.swallowReplies(true); return; }                        // 승인을 적는 문장의 답부터 사라져요
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override public void beforeCommit(boolean readOnly) { road.swallowReplies(true); }   // COMMIT의 답만 사라져요
                    });
                };
                var first = approve(port, "A", "U1", "k1", "B17"); pause(700);
                String truth = st.source("A", "B17") + ", 승인 " + st.db.one("SELECT COUNT(*) FROM approval WHERE bike_id = 'B17'") + "건";
                road.swallowReplies(false); road.cut(); pause(300);
                Said again = approve(port, "A", "U1", "k1", "B17"); for (int i = 0; i < 5 && again.status() != 201; i++) { pause(300); again = approve(port, "A", "U1", "k1", "B17"); }
                say("%s 첫 답 %s   그때 원본 %s", pad(atCommit ? "COMMIT의 답이 사라짐" : "커밋 전 문장의 답이 사라짐", 27), first, truth);
                say("%s 같은 k1로 다시 %s   원본 %s, 승인 %s건", pad("", 27), again, st.source("A", "B17"), st.db.one("SELECT COUNT(*) FROM approval WHERE bike_id = 'B17'"));
                check("1", st.db.one("SELECT COUNT(*) FROM approval WHERE bike_id = 'B17'"), "한 건");
            }
    }
}

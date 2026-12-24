package moduta;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;

/** 네 가지 올바른 구현이 두 DB에서 같은 약속을 지키는지, 일부러 틀린 구현은 걸리는지 확인하고 표로 남겨요. */
class ContractTest {
    static final Map<String, String> NAMES = new LinkedHashMap<>();
    static { NAMES.put("blind", "조건 없음"); NAMES.put("conditional", "조건부 UPDATE"); NAMES.put("version", "@Version"); NAMES.put("locking", "먼저 잠금"); NAMES.put("reserve", "예약"); }
    static final int REPEAT = 5;                                    // 다투는 시험이 있어서 다섯 번씩 해요

    /** 예약은 흐름이 다르고, 승인은 조건부 UPDATE로 해요. 처리 중인 채 1초가 지나면 다음 시도가 넘겨받아요. */
    static Service open(String db, String name) throws Exception {
        return name.equals("reserve") ? new Service(db, "conditional", "--moduta.flow=reserve", "--moduta.lease-seconds=1") : new Service(db, name);
    }

    @Test void 모두_같은_약속을_지켜요() throws Exception {
        var out = new StringBuilder(); var bad = new ArrayList<String>();
        for (var db : Service.DBS.entrySet()) {
            var rows = new LinkedHashMap<String, List<String>>();
            for (String approver : NAMES.keySet()) try (var s = open(db.getKey(), approver)) {
                for (var c : Contract.CASES.entrySet()) {
                    String result = "통과";
                    for (int i = 0; i < REPEAT && result.equals("통과"); i++) {
                        s.reset();
                        try { c.getValue().run(s); assertThat(s.problems()).as("검사 SQL").isZero(); }
                        catch (Exception | AssertionError e) { result = "실패"; if (!approver.equals("blind")) bad.add(db.getValue() + " " + approver + " " + c.getKey() + "\n" + e.getMessage()); }
                    }
                    rows.computeIfAbsent(c.getKey(), k -> new ArrayList<>()).add(result);
                }
            }
            out.append("[").append(db.getValue()).append("] 시험마다 ").append(REPEAT).append("번\n  ").append(String.join(" | ", NAMES.values())).append(" | 시험\n");
            rows.forEach((name, r) -> out.append("  ").append(String.join(" | ", r)).append(" | ").append(name).append("\n"));
            assertThat(rows.get("T3 두 회원이 한 자전거를 다툼").getFirst()).as("틀린 구현은 걸려야 해요").isEqualTo("실패");
        }
        assertThat(bad).isEmpty();
        Path records = Files.createDirectories(Path.of(System.getProperty("moduta.records")));
        Files.writeString(records.resolve("계약-T1~T12.txt"), out);
    }
}

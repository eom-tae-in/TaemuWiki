package ch01;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** 같은 반납 한 건을 네 곳이 어떻게 말하는지 견줘요. 바꾼 뒤에도 같은 말을 하는지는 scripts/01-spread가 봐요. */
public class Spread {
    public static void main(String[] args) {
        var at = Instant.parse("2026-03-31T15:00:00Z");
        var ledger = new ArrayList<Integer>();
        if (args[0].equals("tangled")) {
            new ch01.tangled.service.ReturnHandler().close("B", "R1", at, new HashMap<>(), ledger);
            show(ledger.getFirst(), new ch01.tangled.web.ReturnScreen().message("B", at), new ch01.tangled.report.MonthlyReport().expected("B", List.of(at)),
                 new ch01.tangled.batch.LedgerCheck().check("B", at, ledger.getFirst()));
        } else {
            new ch01.gathered.service.ReturnHandler().close("B", "R1", at, new HashMap<>(), ledger);
            show(ledger.getFirst(), new ch01.gathered.web.ReturnScreen().message("B", at), new ch01.gathered.report.MonthlyReport().expected("B", List.of(at)),
                 new ch01.gathered.batch.LedgerCheck().check("B", at, ledger.getFirst()));
        }
    }

    static void show(int paid, String screen, int report, String check) {
        System.out.printf("원장 %d, 화면 \"%s\", 월 보고 %d, 지급 점검 %s%n", paid, screen, report, check);
    }
}

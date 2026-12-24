import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 금액은 맞는데 두 번 적히는 결함. java LedgerProbe.java [weak | red | green] */
public class LedgerProbe {
    record Row(String rideId, int block, long won) {}

    static final class Ledger {
        final List<Row> rows = new ArrayList<>();
        private final Set<String> seen = new HashSet<>();
        private final boolean onlyOnce;

        Ledger(boolean onlyOnce) { this.onlyOnce = onlyOnce; }

        // #region charge
        /** 한 구간의 요금을 적고 그 금액을 돌려줘요. */
        long charge(String rideId, int block) {
            boolean first = seen.add(rideId + "#" + block);
            if (first || !onlyOnce) rows.add(new Row(rideId, block, 200));
            return 200;
        }
        // #endregion
    }

    public static void main(String[] args) {
        String mode = args.length == 0 ? "weak" : args[0];
        var ledger = new Ledger(mode.equals("green"));

        // #region act
        long won = ledger.charge("R1", 1);
        won = ledger.charge("R1", 1);      // 응답이 늦어서 같은 일을 다시 시켰어요
        // #endregion

        // #region checks
        if (won != 200) throw new AssertionError("won=" + won);
        if (!mode.equals("weak")) {        // 돌려받은 금액 말고, 남은 기록도 세요
            long rows = ledger.rows.size();
            if (rows != 1)
                throw new AssertionError("R1#1 expectedRows=1 actualRows=" + rows);
        }
        // #endregion
        System.out.println(mode + " PASS won=" + won + " rows=" + ledger.rows.size());
    }
}

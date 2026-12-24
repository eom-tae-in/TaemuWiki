package ch27;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeoutException;
import lab.*;
import org.apache.kafka.common.TopicPartition;

/** 결제 → 잠금 해제. 자물쇠가 거절하거나 답이 없을 때 결제를 되돌려요. 일꾼은 바깥 호출 직후에 세 번 죽어요. */
public class Saga {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(Pg.of(args[0]), args[1], args[2], Integer.parseInt(args[3]), args[4].equals("steps")); return; }
        for (String way : List.of("catch", "steps")) {
            String topic = topic("saga", 1), group = group("saga");
            try (var pg = new Pg("saga", "returns", "rental")) {
                for (int i = 1; i <= 30; i++) { String ride = "R" + i; pg.tx(db -> { Pg.run(db, "INSERT INTO saga VALUES (?, 'PAY')", ride); Returns.put(db, topic, ride + "-PAY", ride, "PAY"); return null; }); }
                for (int dieAt : new int[] {7, 12, 15, -1}) spawn(Saga.class, pg.schema, topic, group, "" + dieAt, way).waitFor();
                say("%s", way.equals("catch") ? "한 번에 처리하고, 실패하면 catch에서 환불" : "단계를 적어 두고 한 단계씩, 결과를 모르면 물어보기");
                String paid = "SELECT ride_id FROM bank GROUP BY 1 HAVING sum(won) > 0", open = "SELECT ride_id FROM lock WHERE opened";
                say("  타고 간 사람 %d명, 결제된 채 못 탄 사람 %d명, 돈을 안 내고 탄 사람 %d명", pg.number("SELECT count(*) FROM lock WHERE opened"),
                        pg.rows(paid + " EXCEPT " + open).size(), pg.rows(open + " EXCEPT " + paid).size());
                if (way.equals("steps")) say("  진행표 %s", pg.rows("SELECT step, count(*) FROM saga GROUP BY 1 ORDER BY 1"));
            }
        }
    }

    static int calls, dieAt;
    static void child(Pg pg, String topic, String group, int die, boolean steps) throws Exception {
        dieAt = die;
        try (var c = consumer(group, "max.poll.records", 1); var p = producer("linger.ms", 0)) {
            c.assign(List.of(new TopicPartition(topic, 0)));
            for (int quiet = 0; quiet < 8; ) {
                Returns.relay(pg, p);
                var batch = c.poll(java.time.Duration.ofMillis(200));
                quiet = batch.isEmpty() ? quiet + 1 : 0;
                for (var r : batch) if (steps) step(pg, topic, r.key(), r.value()); else allAtOnce(pg, r.key());
                if (!batch.isEmpty()) c.commitSync();
            }
        }
    }

    static void allAtOnce(Pg pg, String ride) throws Exception {
        if (!pg.rows("SELECT 1 FROM bank WHERE ride_id = ?", ride).isEmpty()) return;             // 이미 결제한 대여는 처리한 것으로 봐요
        // #region catch
        pay(pg, ride + ":PAY", ride, 1000);
        try {
            if (!unlock(pg, ride)) throw new IllegalStateException("자물쇠가 거절");
        } catch (Exception refusedOrTimeout) {
            pay(pg, ride + ":REFUND", ride, -1000);
        }
        // #endregion
    }

    static void step(Pg pg, String topic, String ride, String step) throws Exception {
        // #region steps
        String next = switch (step) {
            case "PAY"    -> { pay(pg, ride + ":PAY", ride, 1000); yield "UNLOCK"; }
            case "UNLOCK" -> { try { yield unlock(pg, ride) ? "DONE" : "REFUND"; }
                               catch (TimeoutException unknown) { yield "CHECK"; } }
            case "CHECK"  -> isOpen(pg, ride) ? "DONE" : "REFUND";         // 모르면 짐작하지 말고 물어봐요
            case "REFUND" -> { pay(pg, ride + ":REFUND", ride, -1000);
                               yield "CANCELLED"; }
            default -> null;                                               // DONE, CANCELLED: 끝
        };
        if (next == null) return;
        pg.tx(db -> {                                                      // 진행표와 다음 할 일을 함께 적어요
            int moved = Pg.run(db, """
                UPDATE saga SET step = ?
                WHERE ride_id = ? AND step = ?""", next, ride, step);
            if (moved == 1) Returns.put(db, topic, ride + "-" + next, ride, next);
            return null;                                                   // 0줄이면 이미 지나간 단계예요
        });
        // #endregion
    }

    // ---- 흉내 낸 바깥 ----
    static void pay(Pg pg, String key, String ride, int won) throws Exception { pg.run("INSERT INTO bank VALUES (?, ?, ?) ON CONFLICT DO NOTHING", key, ride, won); called(); }
    /** 다섯에 하나는 거절하고, 다섯에 하나는 열렸는데 답이 안 와요. */
    static boolean unlock(Pg pg, String ride) throws Exception {
        int kind = Integer.parseInt(ride.substring(1)) % 5; boolean opens = kind != 0;
        pg.run("INSERT INTO lock VALUES (?, ?) ON CONFLICT DO NOTHING", ride, opens); called();
        if (kind == 1) throw new TimeoutException();
        return opens;
    }
    static boolean isOpen(Pg pg, String ride) throws Exception { return pg.number("SELECT count(*) FROM lock WHERE ride_id = ? AND opened", ride) == 1; }
    static void called() { if (++calls == dieAt) Runtime.getRuntime().halt(137); }
}

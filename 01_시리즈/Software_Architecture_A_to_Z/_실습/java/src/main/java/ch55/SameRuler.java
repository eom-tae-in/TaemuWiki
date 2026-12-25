package ch55;

import static kit.Kit.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.regex.Pattern;
import kit.Proc;
import remote.InProcess;
import remote.RentalSide;
import remote.RewardServer;

/** 보상을 따로 둘 때와 다시 합칠 때를 같은 반납 300건, 같은 PostgreSQL, 같은 SQL로 재요. */
public class SameRuler {
    static final int N = 300; static final Instant AT = Instant.parse("2026-03-31T15:00:00Z");
    static double median(double[] ms) { Arrays.sort(ms); return ms[ms.length / 2]; }
    interface One { void go(String id) throws Exception; }
    static double[] time(One work) throws Exception { for (int i = 0; i < 100; i++) work.go("W" + i); var ms = new double[N]; for (int i = 0; i < N; i++) { long t = System.nanoTime(); work.go("R" + i); ms[i] = (System.nanoTime() - t) / 1e6; } return ms; }
    /** 코드에서 통신을 다루는 줄. 줄 수가 곧 비용은 아니지만, 합치면 없어지는 일이 무엇인지 보여요. */
    static long wire(String file) throws Exception { var p = Pattern.compile("Http|URI|JSON|json\\(|timeout|statusCode|BodyPublishers"); try (var l = Files.lines(Path.of("java/src/main/java/remote/" + file))) { return l.filter(x -> !x.startsWith("import") && p.matcher(x).find()).count(); } }

    public static void main(String[] args) throws Exception {
        int[] w = {42, 20, 20}; double[] far, near; String[] dead = new String[2]; int farPaid, nearPaid;
        try (var a = pg(); var admin = pg()) {
            RentalSide.tables(admin); RewardServer.tables(admin); var server = new Proc(RewardServer.class);
            far = time(id -> { RentalSide.close(a, "A", id, "E" + id, "U1", AT); RentalSide.deliverOne(a, server.port); }); farPaid = Integer.parseInt(one(admin, "SELECT count(*) FROM benefits.ledger")); server.kill();
            dead[0] = attempt(() -> { RentalSide.close(a, "A", "RX", "EX", "U1", AT); return "됨"; }); a.rollback();
        }
        try (var a = pg(); var b = pg(); var admin = pg()) {
            RentalSide.tables(admin); RewardServer.tables(admin);
            near = time(id -> { RentalSide.close(a, "A", id, "E" + id, "U1", AT); InProcess.post(b, "A", "E" + id, id, "U1", AT); write(a, "UPDATE rides.outbox SET delivered = true WHERE event_id = ?", "E" + id); a.commit(); }); nearPaid = Integer.parseInt(one(admin, "SELECT count(*) FROM benefits.ledger"));
            sql(admin, "DROP SCHEMA rides CASCADE", "DROP SCHEMA benefits CASCADE");
        }
        row(w, "같은 자로 잰 것", "따로 둔 보상", "다시 합친 보상"); row(w, "켜고 지켜볼 프로그램", "2개", "1개"); row(w, "반납에서 지급까지(가운데 값)", "%.1fms".formatted(median(far)), "%.1fms".formatted(median(near)));
        row(w, "지급한 수(준비 100건 포함)", farPaid + "건", nearPaid + "건"); row(w, "통신을 다루는 코드", (wire("RentalSide.java") + wire("RewardServer.java")) + "줄", wire("InProcess.java") + "줄"); row(w, "보상 프로그램이 죽은 뒤의 반납", dead[0], "함께 죽음");
    }
}

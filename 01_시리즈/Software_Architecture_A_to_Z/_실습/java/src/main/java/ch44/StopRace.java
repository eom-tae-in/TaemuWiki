package ch44;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** 정지와 승인의 단계가 섞이는 순서를 모두 돌려요. 지역의 DB와 대여의 DB는 따로예요. */
public class StopRace {
    static final Connection REGION = h2("region44"), RENTAL = h2("rental44");
    static int now, delay, pressedAt, shownAt; static boolean yes; static int permit;
    record Step(String who, Runnable run) { }

    static boolean open(Connection db) { return one(db, "SELECT open FROM region WHERE id = 'A'").equalsIgnoreCase("true"); }
    static void press() { write(REGION, "UPDATE region SET open = false"); pressedAt = now; }
    static void save() { write(RENTAL, "INSERT INTO rental VALUES('R1', ?)", now); }
    static Step ask() { return new Step("승인", () -> { if (!yes && !first) return; yes = open(REGION); first = false; }); }
    static boolean first;
    static final Step SAVE = new Step("승인", () -> { now += delay; if (yes) save(); });

    static final List<Step> STOP = List.of(new Step("정지", () -> { press(); shownAt = now; }));

    //#region orders
    /** 두 사람의 단계를 섞는 모든 순서. 저마다의 차례는 지켜요. */
    static void orders(List<Step> a, List<Step> b, List<Step> done,
                       Consumer<List<Step>> run) {
        if (a.isEmpty() && b.isEmpty()) { run.accept(done); return; }
        if (!a.isEmpty()) orders(a.subList(1, a.size()), b, plus(done, a), run);
        if (!b.isEmpty()) orders(a, b.subList(1, b.size()), plus(done, b), run);
    }
    //#endregion
    static List<Step> plus(List<Step> done, List<Step> from) { var next = new ArrayList<>(done); next.add(from.getFirst()); return next; }

    static final int[] W = {23, 11, 20};
    static void tryAll(String name, List<Step> stop, List<Step> approve, int promise) {
        int[] n = new int[3];
        for (int d : new int[]{0, 20, 40}) orders(stop, approve, List.of(), order -> {
            sql(REGION, "UPDATE region SET open = true"); sql(RENTAL, "UPDATE region SET open = true", "DELETE FROM rental");
            now = 0; delay = d; pressedAt = shownAt = -1; yes = false; first = true; permit = -1;
            for (var s : order) { s.run().run(); now++; }
            String at = one(RENTAL, "SELECT at FROM rental"); n[0]++;
            if (at == null) return;
            // 단계마다 시각이 1씩 늘어서 같은 때는 없어요
            if (Integer.parseInt(at) > pressedAt) n[1]++;
            if (Integer.parseInt(at) > shownAt + promise) n[2]++;
        });
        row(W, name, n[0] + "가지", n[1] + "가지", n[2] + "가지");
    }

    public static void main(String[] args) {
        for (var db : List.of(REGION, RENTAL)) sql(db, "CREATE TABLE region(id varchar(5) PRIMARY KEY, open boolean)", "INSERT INTO region VALUES('A', true)");
        sql(RENTAL, "CREATE TABLE rental(id varchar(5), at int)");
        row(W, "승인하는 방법", "돌린 경우", "누른 뒤 생긴 대여", "\"멈춤\"이 뜬 뒤 생긴 대여");
        tryAll("묻고 저장", STOP, List.of(ask(), SAVE), 0);
        tryAll("묻고, 다시 묻고 저장", STOP, List.of(ask(), ask(), SAVE), 0);

        //#region permit
        // 지역이 자기 DB에서 "열림"을 보고 30초짜리 표를 줘요
        var take = new Step("승인", () -> { if (open(REGION)) permit = now + 30; });
        var use = new Step("승인", () -> { now += delay; if (now < permit) save(); });
        //#endregion
        tryAll("30초짜리 허락표", STOP, List.of(take, use), 30);

        //#region told
        // 정지를 대여에게 알리고, 대여가 자기 표를 바꾼 뒤에야 "멈춤"이라고 보여요
        var stop = List.of(new Step("정지", StopRace::press),
                new Step("정지", () -> write(RENTAL, "UPDATE region SET open = false")),
                new Step("정지", () -> shownAt = now));
        // 승인은 자기 DB의 한 문장이에요
        var approve = List.of(new Step("승인", () -> { now += delay;
            write(RENTAL, "INSERT INTO rental SELECT 'R1', ? FROM region"
                    + " WHERE id = 'A' AND open", now); }));
        //#endregion
        tryAll("대여가 자기 표로 판단", stop, approve, 0);
        say("\n허락표의 \"멈춤\"은 누르고 30초 뒤에 떠요.");
    }
}

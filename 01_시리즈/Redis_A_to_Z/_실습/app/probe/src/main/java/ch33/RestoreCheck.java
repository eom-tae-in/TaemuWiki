package ch33;

import lab.*;

import java.nio.file.*;
import java.util.*;

import static lab.Lab.*;

/** 백업 뒤에 자전거 40대가 바뀌었고, 누가 Redis를 비웠어요. 백업을 되살리면 바로 열어도 되나요? */
public class RestoreCheck {
    static int version(Lab lab, int i) { String v = lab.cmd().get("lab05:{A:B" + i + "}:rev"); return v == null ? -1 : Integer.parseInt(v); }

    // #region compare
    /** 원본과 하나하나 견줘요. 다른 것의 번호를 모두 돌려줘요. */
    static List<Integer> different(Map<Integer, Bikes.Snap> source, Lab restored) {
        var wrong = new ArrayList<Integer>();
        source.forEach((bike, now) -> {
            if (version(restored, bike) != now.version()) wrong.add(bike);
        });
        return wrong;
    }
    // #endregion
    static Map<Integer, Bikes.Snap> source(Db db) throws Exception {
        var all = new TreeMap<Integer, Bikes.Snap>();
        try (var c = db.source.getConnection(); var r = c.createStatement().executeQuery("SELECT bike_id, version_no, bike_state FROM bike WHERE tenant_id='A'")) {
            while (r.next()) all.put(Integer.parseInt(r.getString(1).substring(1)), new Bikes.Snap(r.getInt(2), r.getString(3)));
        }
        return all;
    }

    public static void main(String[] args) throws Exception {
        Path file = Files.createTempDirectory("rd33").resolve("dump.rdb");
        try (var db = Db.mysql("rd33", 4).run(Bikes.TABLE).run("DELETE FROM bike"); var old = Lab.redis()) {
            var guard = new Guard(old.cmd()); var rows = new StringBuilder("INSERT INTO bike VALUES ");
            for (int i = 1; i <= 1000; i++) {
                rows.append(i == 1 ? "" : ",").append("('A','B").append(i).append("','AVAILABLE',7)");
                guard.seed("A", "B" + i, 7); guard.fill("A", "B" + i, new Bikes.Snap(7, "AVAILABLE"));
            }
            db.run(rows.toString()); old.cmd().setex("lab05:{A:B1}:lease", 60, "owner-1");
            say("자전거 1,000대. 백업하기 전 키 %s개", old.cli("DBSIZE"));
            old.cmd().save(); long backedUp = System.nanoTime();                     // 작은 실습이라 SAVE. 운영에서는 BGSAVE
            sh("docker", "cp", old.container + ":/data/dump.rdb", file.toString());
            pause(2000);
            db.run("UPDATE bike SET bike_state='HELD', version_no=8 WHERE bike_id IN (" + String.join(",", java.util.stream.IntStream.rangeClosed(1, 40).mapToObj(i -> "'B" + i + "'").toList()) + ")");
            for (int i = 1; i <= 40; i++) guard.advance("A", "B" + i, 8);
            old.cli("FLUSHALL"); long lost = System.nanoTime();
            say("40대가 v8로 바뀐 뒤 사고. 남은 키 %s개", old.cli("DBSIZE"));

            try (var restored = Lab.from(file)) {
                double up = (System.nanoTime() - lost) / 1e9;
                var truth = source(db); var wrong = different(truth, restored);
                say("되살린 서버: 키 %s개, 원본과 버전이 다른 자전거 %d대", restored.cli("DBSIZE"), wrong.size());
                var g = new Guard(restored.cmd());
                say("이대로 열면: B3 화면 %s, 원본 %s", g.read("A", "B3"), truth.get(3));
                // #region repair
                for (int bike : wrong) {
                    var now = truth.get(bike);
                    g.advance("A", "B" + bike, now.version());   // 버전 기억부터 올리고
                    g.fill("A", "B" + bike, now);                // 지금 상태를 채워요
                }
                // #endregion
                double ok = (System.nanoTime() - lost) / 1e9;
                say("원본으로 고친 뒤: 다른 자전거 %d대, 느린 조회가 가져온 옛 v7 채우기 = %s", different(source(db), restored).size(), g.fill("A", "B3", new Bikes.Snap(7, "AVAILABLE")));
                say("백업 뒤 잃은 구간 %.0f초, 켜지기까지 %.1f초, 열어도 되기까지 %.1f초", (lost - backedUp) / 1e9, up, ok);
                check(0, different(source(db), restored).size(), "모두 같아요");
            }
        } finally { Files.deleteIfExists(file); }
    }
}

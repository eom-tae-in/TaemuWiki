package ch21;

import io.lettuce.core.*;
import lab.*;

import static lab.Lab.*;

/** 표시를 쓴 직후와 DB에 커밋한 직후에 프로세스를 정말로 죽여요. 같은 요청이 다시 오면 무엇이라고 답하나요? */
public class Crash {
    static final String MARK = "lab05:{A:U1}:idem:k1";

    /** 따로 띄운 프로세스가 하는 일. */
    public static class Worker {
        public static void main(String[] a) throws Exception {
            int port = Integer.parseInt(a[0]); String way = a[2], dieAt = a[3];
            var client = RedisClient.create(RedisURI.create("127.0.0.1", port));
            var redis = client.connect().sync();
            try (var db = Db.attach(a[1])) {
                var approvals = new Approvals(db) { @Override protected String newId() { return "R" + (count() + 1); } };
                String answer;
                switch (way) {
                    // #region markonly
                    case "표시만 믿기" -> {
                        var first = SetArgs.Builder.nx().ex(60);
                        if (redis.set(MARK, "1", first) == null) answer = "200 이미 처리했어요";
                        else {
                            if (dieAt.equals("표시 직후")) die();
                            answer = approvals.approve("A", "U1", "k1", "B17").toString();
                            if (dieAt.equals("커밋 직후")) die();
                        }
                    }
                    // #endregion
                    // #region markafter
                    case "끝나고 표시" -> {
                        if (redis.get(MARK) != null) answer = "200 이미 처리했어요";
                        else {
                            answer = noHistory(db);                       // 원본에 요청 번호가 없는 옛 코드
                            if (dieAt.equals("커밋 직후")) die();
                            redis.setex(MARK, 60, "1");
                        }
                    }
                    // #endregion
                    default -> {
                        var gate = new Gate(redis, approvals);
                        if (dieAt.equals("표시 직후")) gate.afterMark = Lab::die;
                        if (dieAt.equals("커밋 직후")) gate.afterCommit = Lab::die;
                        answer = gate.approve("A", "U1", "k1", "B17");
                    }
                }
                say("%s", answer);
            } finally { client.shutdown(0, 0, java.util.concurrent.TimeUnit.SECONDS); }
        }
        static String noHistory(Db db) throws Exception {
            try (var c = db.source.getConnection()) {
                c.setAutoCommit(false);
                var free = Db.rows(c, "SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE'");
                if (free.isEmpty()) { c.rollback(); return "409 BIKE_UNAVAILABLE"; }
                Bikes.approve(c, "A", "B17", Integer.parseInt(free.getFirst())); c.commit();
                return "201 승인";
            }
        }
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            for (String way : new String[]{"표시만 믿기", "끝나고 표시", "원본이 판정"})
                for (String dieAt : new String[]{"표시 직후", "커밋 직후"}) {
                    if (way.equals("끝나고 표시") && dieAt.equals("표시 직후")) continue;      // 표시가 맨 끝이라 이 자리가 없어요
                    lab.cmd().del(MARK);
                    try (var db = Db.mysql("rd21", 4).run(Approvals.TABLES)) {
                        var a = ended(child(Worker.class, lab.port, db.schema, way, dieAt));
                        String bike = db.one("SELECT bike_state FROM bike WHERE tenant_id='A' AND bike_id='B17'");
                        var again = ended(child(Worker.class, lab.port, db.schema, way, "안 죽음"));
                        String later = "";
                        if (again.contains("IN_PROGRESS")) { pause(Gate.DOING_MS); later = " → 3초 뒤 " + ended(child(Worker.class, lab.port, db.schema, way, "안 죽음")).substring(3); }
                        say("%s %s 죽음(코드 %s), 그때 원본 %s", pad(way, 14), dieAt, a.split(":")[0], bike);
                        say("               다시 요청: %s%s", again.substring(3), later);
                        say("               원본 %s, 승인 기록 %s건", db.one("SELECT CONCAT(version_no,':',bike_state) FROM bike WHERE tenant_id='A' AND bike_id='B17'"), db.one("SELECT COUNT(*) FROM approval"));
                    }
                }
        }
    }
}

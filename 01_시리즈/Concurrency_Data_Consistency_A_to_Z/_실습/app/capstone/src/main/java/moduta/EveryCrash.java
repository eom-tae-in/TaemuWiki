package moduta;

import static moduta.Db.*;

import java.util.*;

/** 대여 하나의 하루. 일곱 자리에서 프로세스를 끄고, 두 번은 요금 작업을 쉬게 해요. 다시 켜면 모두 같은 끝에 닿을까요? */
class EveryCrash {
    // #region day
    static final List<String> DAY = List.of(
            "요금 10:05", "요금 10:31", "반납", "릴레이", "보상");
    // #endregion
    static final Map<String, String> CRASHES = new LinkedHashMap<>();
    static {
        CRASHES.put("요금을 넣고 커밋 전", "요금 10:31"); CRASHES.put("요금을 커밋한 뒤", "요금 10:31"); CRASHES.put("요금 작업이 10:05를 건너뜀", ""); CRASHES.put("요금 작업이 하루 종일 쉼", "");
        CRASHES.put("반납을 적고 커밋 전", "반납"); CRASHES.put("반납을 커밋한 뒤", "반납"); CRASHES.put("소식을 보내고 표시 전", "릴레이");
        CRASHES.put("보상을 주고 커밋 전", "보상"); CRASHES.put("보상을 커밋한 뒤", "보상");
    }
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (var c : CRASHES.entrySet()) {
                db.run("fee.sql"); db.run("event.sql"); var topic = Topic.fresh("day", 1);
                for (String job : DAY) {
                    if (c.getValue().isEmpty() && (job.equals("요금 10:05") || c.getKey().contains("하루 종일") && job.startsWith("요금"))) continue;                    // 그 시각에 아무도 안 돌았어요
                    if (job.equals(c.getValue())) {
                        try (var dead = new Child(Station.class, db.name, topic.name, job, c.getKey())) { dead.hear("꺼짐"); dead.process.waitFor(); }
                        say("%s 꺼짐 | 남은 기록: %s", c.getKey(), left(db, topic));
                    }
                    work(db, topic, job);                                                             // 처음부터 다시
                }
                if (c.getValue().isEmpty()) say("%s | 남은 기록: 없음", c.getKey());
                var bad = Audit.problems(db); String end = end(db, topic);
                say("  끝: %s, 대사에서 찾은 문제 %d건", end, bad.size());
                must(bad.isEmpty() && end.contains("순액 400원") && end.contains("보상 1건, 지갑 1,200점"), end + bad);
            }
        });
    }
    static void work(Db db, Topic topic, String job) throws Exception { try (var p = new Child(Station.class, db.name, topic.name, job, "-")) { p.process.waitFor(); must(p.process.exitValue() == 0, job); } }
    static String left(Db db, Topic topic) throws Exception {
        return new Charger(db).books("R1").replaceAll(" 순액.*", "") + ", 반납 시각 " + (db.jdbc.sql("SELECT COUNT(*) FROM rental WHERE returned_at IS NOT NULL").query(Integer.class).single() == 1 ? "있음" : "없음")
                + ", 안 보낸 소식 " + db.jdbc.sql("SELECT COUNT(*) FROM outbox WHERE sent_at IS NULL").query(Integer.class).single() + ", 토픽 " + topic.count() + ", 받은 기록 " + db.count("receipt") + ", 읽은 위치 " + topic.committed("rewards-" + topic.name);
    }
    static String end(Db db, Topic topic) { return new Charger(db).books("R1") + String.format(", 토픽 %d건, 보상 %d건, 지갑 %,d점", topic.count(), db.count("reward_grant"), new Rewards(db).balance()); }
}

package moduta;

import static moduta.Db.*;

/** 소비자가 꺼지는 자리 셋. 새 소비자가 이어받으면 200점은 몇 번 들어갈까요? */
class CrashPoints {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (var c : new String[][]{{"수신 기록 뒤", "after"}, {"DB 커밋 뒤", "after"}, {"위치만 적은 뒤", "first"}}) {
                db.run("event.sql"); var topic = Topic.fresh("rewards", 1); topic.send("R1", new Reward("A", "E1", "R1", "RETURN", 200, 8).body()); var x = new Rewards(db);
                try (var app = new Child(RewardApp.class, db.name, topic.name, c[0], c[1])) { app.hear("꺼짐"); }
                say("%s에 꺼짐: 수신 기록 %d, 잔액 %,d, 적힌 위치 %d", c[0], db.count("receipt"), x.balance(), topic.committed("rewards-" + topic.name));
                try (var next = new Child(RewardApp.class, db.name, topic.name, "-", "after")) {
                    String said; try { said = next.hear("판정"); Thread.sleep(300); } catch (IllegalStateException nothing) { said = "아무것도 오지 않음"; }
                    say("  새 소비자: %s, 잔액 %,d, 적힌 위치 %d", said, x.balance(), topic.committed("rewards-" + topic.name));
                }
                must(x.balance() == (c[1].equals("first") ? 1000 : 1200), "예상과 달라요");
            }
        });
    }
}

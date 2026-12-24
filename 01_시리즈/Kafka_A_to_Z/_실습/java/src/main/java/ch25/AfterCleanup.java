package ch25;

import static lab.Lab.*;

import lab.*;
import lab.Rewards.Event;

/** 오래된 수신 기록을 지운 뒤, 그 사건을 다시 읽어요. */
public class AfterCleanup {
    public static void main(String[] args) throws Exception {
        try (var pg = new Pg("cleanup", "rewards")) {
            var old = Event.of("A", "R1", "E1", 200, 0);
            say("처음 → %s", Rewards.apply(pg, old));
            pg.run("UPDATE inbox SET received_at = now() - interval '40 days'");
            say("30일 지난 수신 기록 지우기 → %d줄", pg.run("DELETE FROM inbox WHERE received_at < now() - interval '30 days'"));
            say("40일 전 것을 다시 읽으면 → %s, 지급 %d건", Rewards.apply(pg, old), pg.number("SELECT count(*) FROM payout"));
        }
    }
}

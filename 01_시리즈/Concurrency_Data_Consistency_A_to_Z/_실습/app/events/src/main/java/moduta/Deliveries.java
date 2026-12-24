package moduta;

import static moduta.Db.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** T17: 네 번의 배달을 Kafka로 보내고, 실제 두 DB의 유일 제약으로 판정해요. */
class Deliveries {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("event.sql"); var topic = Topic.fresh("rewards", 1); var rewards = new Rewards(db);
            var e1 = new Reward("A", "E1", "R1", "RETURN", 200, 8);
            var four = List.of(e1, e1, new Reward("A", "E2", "R1", "RETURN", 200, 8), new Reward("A", "E1", "R1", "RETURN", 900, 8), new Reward("A", "E3", "R1", "RETURN", 900, 8));
            for (var e : four) topic.send(e.rideId(), e.body());
            var seen = new ArrayList<String>();
            try (var c = Topic.consumer("rewards-" + topic.name)) {
                c.subscribe(List.of(topic.name));
                while (seen.size() < 5) for (var r : c.poll(Duration.ofMillis(500))) {
                    var e = Reward.of(r.value()); var result = rewards.accept(e); c.commitSync();
                    seen.add(result.name()); say("%s, %s, %d점: %s, 수신 기록 %d, 지급 %d, 잔액 %,d", e.eventId(), e.rideId(), e.points(), result, db.count("receipt"), db.count("reward_grant"), rewards.balance());
                }
            }
            must(seen.equals(List.of("APPLIED", "REPLAY", "SAME_GRANT", "CONFLICT", "CONFLICT")) && rewards.balance() == 1200, "" + seen);
            int once = 0;
            try (var pool = Executors.newFixedThreadPool(2)) {
                for (int i = 0; i < 50; i++) {
                    db.run("event.sql"); var a = pool.submit(() -> new Rewards(db).accept(e1)); var b = pool.submit(() -> new Rewards(db).accept(new Reward("A", "E2", "R1", "RETURN", 200, 8))); a.get(); b.get();
                    if (rewards.balance() == 1200 && db.count("reward_grant") == 1) once++;
                }
            }
            say("E1과 E2를 두 소비자가 동시에, 50번: 지급 한 건, 잔액 1,200이 %d번", once); must(once == 50, "한 번");
        });
    }
}

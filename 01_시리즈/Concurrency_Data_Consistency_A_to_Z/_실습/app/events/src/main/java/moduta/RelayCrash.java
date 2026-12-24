package moduta;

import static moduta.Db.*;

/** 브로커는 저장했는데, 릴레이가 "보냈다"고 적기 전에 꺼졌어요. */
class RelayCrash {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("event.sql"); var topic = Topic.fresh("returns", 1);
            try (var app = new Child(RideReturn.class, db.name, topic.name, "outbox", "-")) { app.hear("끝"); }
            try (var relay = new Child(Relay.class, db.name, topic.name, "보낸 직후")) { relay.hear("꺼짐"); }
            say("보낸 직후 릴레이가 꺼짐: 토픽 %d건, 안 보낸 기록 %d건", topic.count(), db.count("outbox WHERE sent_at IS NULL"));
            try (var relay = new Child(Relay.class, db.name, topic.name, "-")) { relay.hear("릴레이"); }
            var all = topic.all(); long ids = all.stream().map(r -> Reward.of(r.value()).eventId()).distinct().count();
            say("릴레이를 다시 켜면: 토픽 %d건, 서로 다른 이벤트 번호 %d개, 안 보낸 기록 %d건", all.size(), ids, db.count("outbox WHERE sent_at IS NULL"));
            must(all.size() == 2 && ids == 1, "같은 이벤트가 두 번");
        });
    }
}

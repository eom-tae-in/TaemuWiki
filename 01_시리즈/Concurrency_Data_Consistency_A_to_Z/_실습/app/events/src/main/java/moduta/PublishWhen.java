package moduta;

import static moduta.Db.*;

/** 반납을 저장하고 이벤트를 보내는 세 방법. 하필 그 사이에 프로세스가 꺼져요. */
class PublishWhen {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (var c : new String[][]{{"first", "커밋 직전", "커밋 전에 보냄"}, {"after", "커밋 직후", "커밋 뒤에 보냄"}, {"outbox", "커밋 직후", "함께 적어 둠"}}) {
                db.run("event.sql"); var topic = Topic.fresh("returns", 1);
                try (var app = new Child(RideReturn.class, db.name, topic.name, c[0], c[1])) { app.hear("꺼짐 " + c[1]); }
                String state = db.jdbc.sql("SELECT ride_state FROM ride WHERE ride_id = 'R1'").query(String.class).single();
                say("%s, %s에 꺼짐: DB %s, 토픽 %d건, 안 보낸 기록 %d건", c[2], c[1], state.equals("RETURNED") ? "반납됨" : "타는 중", topic.count(), db.count("outbox WHERE sent_at IS NULL"));
                if (c[0].equals("outbox")) try (var relay = new Child(Relay.class, db.name, topic.name, "-")) { String said = relay.hear("릴레이"); say("  다시 켠 %s: 토픽 %d건, 안 보낸 기록 %d건", said, topic.count(), db.count("outbox WHERE sent_at IS NULL")); must(topic.count() == 1, "한 건"); }
            }
        });
    }
}

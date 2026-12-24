package ch24;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import lab.*;
import org.apache.kafka.clients.producer.*;

/** 반납을 DB에 적고 Kafka에 알리는 네 방법. 두 일 사이에서 꺼질 때, DB가 거절할 때, 브로커가 없을 때의 결말을 봐요. */
public class DualWrite {
    static final List<String> WAYS = List.of("DB 먼저, 그다음 Kafka", "Kafka 먼저, 그다음 DB", "커밋 뒤 콜백에서 Kafka", "편지함에 함께 적기");
    static final List<String> TROUBLES = List.of("두 일 사이에서 꺼짐", "DB가 거절", "브로커가 없음");

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(Integer.parseInt(args[0]), Integer.parseInt(args[1]), args[2], args[3]); return; }
        var pool = Executors.newFixedThreadPool(3); var jobs = new ArrayList<Future<String>>();
        for (int w = 0; w < 4; w++) for (int t = 0; t < 3; t++) { int way = w, trouble = t; jobs.add(pool.submit(() -> once(way, trouble))); }
        for (int i = 0; i < jobs.size(); i++) {
            if (i % 3 == 0) say("%s", WAYS.get(i / 3));
            say("  %s → %s", TROUBLES.get(i % 3), jobs.get(i).get());
        }
        pool.shutdown();
    }

    static String once(int way, int trouble) throws Exception {
        String topic = topic("four-ways", 1);
        try (var pg = new Pg("four_ways", "returns"); var p = producer()) {
            if (trouble != 1) Returns.rent(pg, "A", "R1");                       // 거절되는 경우: 그런 대여가 없어요
            spawn(DualWrite.class, "" + way, "" + trouble, pg.schema, topic).waitFor();
            Returns.relay(pg, p);                                                // 다시 켜진 서비스가 할 수 있는 일은 편지함 보기뿐이에요
            long db = pg.number("SELECT count(*) FROM ride WHERE state = 'RETURNED'"), kafka = all(topic).size();
            return "반납 %d건, 사건 %d건%s".formatted(db, kafka, db == kafka ? "" : db > kafka ? " (알림이 빠짐)" : " (없는 반납을 알림)");
        }
    }

    static void child(int way, int trouble, String schema, String topic) throws Exception {
        var pg = Pg.of(schema); String key = "A:R1", body = Returns.body("E1", "A", "R1");
        Runnable die = () -> { if (trouble == 0) Runtime.getRuntime().halt(137); };
        try (var producer = trouble == 2 ? producer("bootstrap.servers", "127.0.0.1:9", "max.block.ms", 500) : producer()) {
            var event = new ProducerRecord<>(topic, key, body);
            Pg.Work<Void> giveBack = db -> { if (!Returns.giveBack(db, "A", "R1")) throw new IllegalStateException("그런 대여가 없어요"); return null; };
            switch (way) {
                // #region ways
                case 0 -> { pg.tx(giveBack); die.run(); producer.send(event).get(); }
                case 1 -> { producer.send(event).get(); die.run(); pg.tx(giveBack); }
                case 2 -> {
                    var afterCommit = new ArrayList<Runnable>();
                    pg.tx(db -> {
                        afterCommit.add(() -> producer.send(event));
                        return giveBack.in(db);
                    });
                    die.run(); afterCommit.forEach(Runnable::run);
                }
                case 3 -> {
                    pg.tx(db -> {
                        Returns.put(db, topic, "E1", key, body);
                        return giveBack.in(db);
                    });
                    die.run(); Returns.relay(pg, producer);
                }
                // #endregion
            }
        } catch (Exception shown) { }                                            // 결말은 밖에서 DB와 토픽을 직접 봐요
    }
}

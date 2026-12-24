package ops;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.*;
import lab.Watch;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 1번 파티션만 밀리는 세 가지 까닭. 겉모습은 같지만, 5초 간격으로 두 번 물으면 갈려요(장애 대응서). */
public class TellApart {
    static final int GAP = 5;

    public static void main(String[] args) throws Exception {
        say("%s%s%s%s%s%s", wide("1번 파티션이 밀린 까닭", 24), wide("밀린 양", 10), wide(GAP + "초 동안 끝낸 것", 18), wide("들어온 것", 12), wide("앱의 오류", 12), "나이");
        for (String why : List.of("한 건에서 되풀이", "답을 끝없이 기다림", "한 지역에 몰림")) look(why);
    }

    static void look(String why) throws Exception {
        String topic = topic("apart", 3), group = group("rewards"); var stop = new AtomicBoolean(); var errors = new AtomicInteger();
        boolean poison = why.startsWith("한 건"), hang = why.startsWith("답을"), hot = why.endsWith("몰림");
        var threads = new ArrayList<Thread>();
        for (int m = 0; m < 3; m++) {
            int mine = m;
            var t = new Thread(() -> {
                try (var c = consumer(group, "max.poll.records", 10)) {
                    var tp = new TopicPartition(topic, mine); c.assign(List.of(tp)); c.commitSync(Map.of(tp, new OffsetAndMetadata(0))); c.seek(tp, 0);
                    while (!stop.get()) for (var r : c.poll(Duration.ofMillis(100))) {
                        if (mine == 1 && r.offset() == 20 && poison) { errors.incrementAndGet(); Thread.sleep(200); c.seek(tp, 20); break; }   // 같은 자리에서 다시
                        while (mine == 1 && r.offset() == 20 && hang && !stop.get()) Thread.sleep(50);                                        // 시간 한도가 없는 바깥 호출
                        Thread.sleep(8); c.commitSync(Map.of(tp, new OffsetAndMetadata(r.offset() + 1)));
                    }
                } catch (Exception e) { e.printStackTrace(); }
            });
            t.start(); threads.add(t);
        }
        try (var p = producer("linger.ms", 0); var watch = new Watch()) {
            var feed = new Thread(() -> {                                    // 1초에 60건. 몰릴 때는 1번에만 200건을 더해요
                try {
                    for (int tick = 0; !stop.get(); tick++) {
                        for (int i = 0; i < 6; i++) p.send(new ProducerRecord<>(topic, i % 3, "A:R" + tick + i, "E"));
                        if (hot) for (int i = 0; i < 20; i++) p.send(new ProducerRecord<>(topic, 1, "B:R" + tick + i, "E"));
                        Thread.sleep(100);
                    }
                } catch (InterruptedException e) { /* 끝 */ }
            });
            feed.start(); Thread.sleep(6000);
            long saved = saved(group, topic, 1), end = end(topic, 1); int seen = errors.get(); Thread.sleep(GAP * 1000L);
            var row = watch.look(group, topic).get(1);
            say("%s%s%s%s%s%.0f초", wide(why, 24), wide(row.lag() + "건", 10), wide(saved(group, topic, 1) - saved + "건", 18), wide(end(topic, 1) - end + "건", 12), wide(errors.get() - seen + "번", 12), row.age() / 1000.0);
            stop.set(true); feed.join(); for (var t : threads) t.join();
        }
    }
}

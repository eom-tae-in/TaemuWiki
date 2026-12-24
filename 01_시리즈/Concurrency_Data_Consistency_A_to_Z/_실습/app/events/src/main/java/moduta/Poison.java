package moduta;

import static moduta.Db.must;

import java.time.Duration;
import java.util.*;

/** 읽을 수 없는 이벤트 하나가 끼었어요. 계속 다시 하면? 치우고 가면? 같은 대여의 뒤 이벤트는? */
class Poison {
    record Item(String key, String body) { }
    public static void main(String[] args) throws Exception {
        for (String how : List.of("계속 다시 함", "세 번 뒤 격리", "격리하고 같은 대여도 함께")) {
            var topic = Topic.fresh("poison", 1); var side = Topic.fresh("poison-side", 1);
            for (var i : List.of(new Item("R1", "ok"), new Item("R2", "깨짐"), new Item("R3", "ok"), new Item("R2", "ok"), new Item("R4", "ok"))) topic.send(i.key(), i.body());
            var done = new ArrayList<String>(); var held = new HashSet<String>(); int tries = 0;
            try (var c = Topic.consumer("g-" + topic.name)) {
                c.subscribe(List.of(topic.name));
                for (long end = System.nanoTime() + 6_000_000_000L; System.nanoTime() < end && done.size() + side.count() < 5; ) for (var r : c.poll(Duration.ofMillis(200))) {
                    boolean good = r.value().equals("ok"); boolean blocked = how.endsWith("함께") && held.contains(r.key());
                    if (good && !blocked) { done.add(r.key()); c.commitSync(); continue; }
                    if (!blocked && how.equals("계속 다시 함") | (!blocked && ++tries < 3)) { Thread.sleep(50); c.seek(new org.apache.kafka.common.TopicPartition(r.topic(), r.partition()), r.offset()); continue; }
                    side.send(r.key(), r.value()); held.add(r.key()); c.commitSync();
                }
            }
            System.out.printf("%s: 처리한 대여 %s, 격리 %s, 남은 것 %d건%n", how, done, side.all().stream().map(x -> x.key()).toList(), 5 - done.size() - side.count());
            must(done.size() == (how.startsWith("계속") ? 1 : how.endsWith("함께") ? 3 : 4), "예상과 달라요");
        }
    }
}

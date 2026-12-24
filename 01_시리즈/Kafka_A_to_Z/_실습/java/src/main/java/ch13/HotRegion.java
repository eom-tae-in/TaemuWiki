package ch13;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import lab.Crew;
import org.apache.kafka.clients.producer.*;

/** C05: 지역 A가 90%인 반납 900건을 소비자 셋이 처리해요. 키를 지역으로 할 때와 자전거로 할 때를 견줘요. */
public class HotRegion {
    record Ride(String region, String bike, int seq) {}
    public static void main(String[] args) throws Exception {
        var random = new Random(6); var rides = new ArrayList<Ride>();
        for (int i = 0; i < 900; i++) rides.add(new Ride(random.nextInt(10) < 9 ? "A" : "B", "B" + random.nextInt(300), i));
        run("키 = 지역", rides, r -> r.region());
        run("키 = 지역:자전거", rides, r -> r.region() + ":" + r.bike());
    }

    static void run(String name, List<Ride> rides, Function<Ride, String> key) throws Exception {
        String topic = topic("hot", 3), group = group("hot");
        try (var crew = new Crew(topic, group, (who, r) -> Thread.sleep(5), "max.poll.records", 10); var admin = admin()) {
            for (int i = 1; i <= 3; i++) crew.join("소비자" + i);
            crew.settle(3, 3);
            try (var producer = producer()) { for (var r : rides) producer.send(new ProducerRecord<>(topic, key.apply(r), r.region() + ":" + r.bike() + "," + r.seq())); }
            long t0 = System.nanoTime(); Thread.sleep(1000);
            var in = new ArrayList<Long>(); var late = new ArrayList<Long>();
            for (int p = 0; p < 3; p++) { in.add(end(topic, p)); late.add(end(topic, p) - Objects.requireNonNullElse(saved(group, topic, p), 0L)); }
            await(60, "모두", () -> crew.members.stream().mapToInt(m -> m.got).sum() >= rides.size());
            say("%s", name);
            say("  들어온 건수 %s, 1초 뒤 밀린 건수 %s, 다 끝난 때 %.1f초", in, late, (System.nanoTime() - t0) / 1e9);
        }
        var last = new HashMap<String, Integer>(); boolean ordered = true;
        var byPlace = all(topic); byPlace.sort(Comparator.comparingInt((org.apache.kafka.clients.consumer.ConsumerRecord<String, String> r) -> r.partition()).thenComparingLong(r -> r.offset()));
        for (var r : byPlace) { var v = r.value().split(","); int seq = Integer.parseInt(v[1]); ordered &= last.merge(v[0] + "@" + r.partition(), seq, Math::max) == seq; }
        say("  같은 자전거끼리의 순서: %s, 지역 전체의 순서: %s", ordered ? "지켜짐" : "어긋남", regionOrdered(byPlace) ? "지켜짐" : "여러 파티션에 나뉨");
    }
    static boolean regionOrdered(List<org.apache.kafka.clients.consumer.ConsumerRecord<String, String>> all) { return all.stream().filter(r -> r.value().startsWith("A:")).map(r -> r.partition()).distinct().count() == 1; }
}

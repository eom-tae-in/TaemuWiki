package ch43;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.NewTopic;

/** 1번과 2번은 방 A, 3번은 방 B에 있어요. 그 사실을 Kafka에 알려 준 때와 아닌 때, 사본이 어디에 놓이는지 세요. */
public class Racks {
    public static void main(String[] args) throws Exception {
        String topic = "lab06-racks-" + Integer.toHexString(new Random().nextInt(0x1000, 0x10000));
        try (var admin = admin()) {
            say("브로커가 아는 방: %s", admin.describeCluster().nodes().get().stream().sorted(Comparator.comparing(n -> n.id())).map(n -> n.id() + "번 " + (n.rack() == null ? "모름" : n.rack())).toList());
            admin.createTopics(List.of(new NewTopic(topic, 12, (short) 2))).all().get(20, TimeUnit.SECONDS); Thread.sleep(1000);
            var spots = new TreeMap<String, Integer>(); int[] copies = new int[4]; int sameRoom = 0;
            for (var p : admin.describeTopics(List.of(topic)).allTopicNames().get(20, TimeUnit.SECONDS).get(topic).partitions()) {
                var at = p.replicas().stream().map(n -> n.id()).sorted().toList(); spots.merge(at.toString(), 1, Integer::sum);
                at.forEach(i -> copies[i]++); if (!at.contains(3)) sameRoom++;
            }
            say("사본 두 벌이 놓인 곳: %s", spots);
            say("브로커마다 가진 사본: 1번 %d, 2번 %d, 3번 %d", copies[1], copies[2], copies[3]);
            say("방 A의 전기가 나가면 사본이 모두 꺼지는 파티션: 12개 가운데 %d개", sameRoom);
        }
    }
}

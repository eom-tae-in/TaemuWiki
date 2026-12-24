package ch14;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.Crew;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.config.*;

/** C02: 두 프로토콜의 그룹을 Admin으로 들여다보고, 어긋나는 설정을 적으면 무슨 일이 생기는지 봐요. */
public class WhoDecides {
    public static void main(String[] args) throws Exception {
        for (String protocol : List.of("classic", "consumer")) {
            String topic = topic("decides", 3), group = group("decides");
            try (var crew = new Crew(topic, group, (who, r) -> {}, "group.protocol", protocol); var admin = admin()) {
                crew.join("A"); crew.join("B"); crew.settle(2, 3);
                var d = admin.describeConsumerGroups(List.of(group)).all().get(10, TimeUnit.SECONDS).get(group);
                say("%s: 그룹 종류 %s, 나누는 방법 %s, 구성원 세대 %s", protocol, d.type(), d.partitionAssignor(), d.members().stream().map(m -> m.memberEpoch().map(String::valueOf).orElse("모름")).toList());
            }
        }
        try (var admin = admin()) {
            var broker = new ConfigResource(ConfigResource.Type.BROKER, "1");
            var c = admin.describeConfigs(List.of(broker)).all().get(10, TimeUnit.SECONDS).get(broker);
            for (String k : List.of("group.consumer.session.timeout.ms", "group.consumer.heartbeat.interval.ms", "group.consumer.assignors")) say("브로커 %s = %s", k, c.get(k).value().replace("org.apache.kafka.coordinator.group.assignor.", ""));
        }
        for (Object[] s : List.<Object[]>of(new Object[] {"session.timeout.ms", 10000}, new Object[] {"heartbeat.interval.ms", 1000}, new Object[] {"partition.assignment.strategy", "org.apache.kafka.clients.consumer.RangeAssignor"}))
            try (var c = consumer("lab06-x", "group.protocol", "consumer", s[0], s[1])) { say("consumer에 %s → 받아 줌", s[0]); }
            catch (Exception e) { say("consumer에 %s → 시작 실패%n  %s", s[0], (e instanceof ConfigException ? e : Objects.requireNonNullElse(e.getCause(), e)).getMessage().replace(" cannot be", "%n  cannot be".formatted())); }
    }
}

package ch14;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.common.TopicPartition;

/** assign은 그룹에 들어가지 않아요. 둘이 같은 파티션을 읽어도 아무도 말리지 않아요. */
public class AssignAlone {
    public static void main(String[] args) throws Exception {
        String topic = topic("alone", 2), group = group("alone");
        try (var producer = producer()) { for (int i = 1; i <= 4; i++) send(producer, topic, 0, "A:R" + i, "E" + i); }
        var p0 = new TopicPartition(topic, 0);
        try (var one = consumer(group); var two = consumer(group); var admin = admin()) {
            // #region assign
            one.assign(List.of(p0));                     // 0번을 내가 읽겠다고 정해요
            two.assign(List.of(p0));                     // 다른 프로그램도 같은 것을 정했어요
            // #endregion
            say("하나: %s", take(one, 4).stream().map(r -> r.value()).toList());
            say("둘:   %s", take(two, 4).stream().map(r -> r.value()).toList());
            one.commitSync();
            var d = admin.describeConsumerGroups(List.of(group)).all().get(10, TimeUnit.SECONDS).get(group);
            say("그룹의 구성원 %d명, 상태 %s, 저장한 위치 %d", d.members().size(), d.groupState(), saved(group, topic, 0));
        }
    }
}

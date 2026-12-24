package ch43;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.*;

/** 재시작이 끝난 뒤 리더가 한쪽에 몰려 있는지 세고, 원래 자리로 돌려놔요. */
public class LeadersBack {
    static String topic;
    public static void main(String[] args) throws Exception {
        topic = "lab06-leaders-" + Integer.toHexString(new Random().nextInt(0x1000, 0x10000));
        try (var admin = admin()) {
            admin.createTopics(List.of(new NewTopic(topic, 9, (short) 3))).all().get(20, TimeUnit.SECONDS); settle(admin);
            say("%s1번  2번  3번   (맡은 리더 수, 파티션 9개)", wide("언제", 30)); count(admin, "처음");
            for (int n : List.of(1, 2, 3)) { cluster("stop", "" + n); cluster("boot", "" + n); settle(admin); count(admin, n + "번을 껐다 켠 뒤"); }
            // #region elect
            var parts = new HashSet<TopicPartition>();
            for (int i = 0; i < 9; i++) parts.add(new TopicPartition(topic, i));
            var moved = admin.electLeaders(ElectionType.PREFERRED, parts)
                .partitions().get(20, TimeUnit.SECONDS);
            // #endregion
            say("(리더를 옮긴 파티션 %d개, 이미 제자리라 그대로 둔 파티션 %d개)", moved.values().stream().filter(Optional::isEmpty).count(), moved.values().stream().filter(Optional::isPresent).count());
            settle(admin); count(admin, "우선 리더로 돌려놓은 뒤");
        }
    }
    static List<TopicPartitionInfo> parts(org.apache.kafka.clients.admin.Admin a) throws Exception { return a.describeTopics(List.of(topic)).allTopicNames().get(20, TimeUnit.SECONDS).get(topic).partitions(); }
    static void settle(org.apache.kafka.clients.admin.Admin a) throws Exception { await(60, "ISR 3", () -> { try { return parts(a).size() == 9 && parts(a).stream().allMatch(p -> p.isr().size() == 3); } catch (Exception e) { return false; } }); }
    static void count(org.apache.kafka.clients.admin.Admin a, String when) throws Exception {
        int[] n = new int[4]; for (var p : parts(a)) n[p.leader().id()]++; say("%s%d    %d    %d", wide(when, 30), n[1], n[2], n[3]);
    }
}

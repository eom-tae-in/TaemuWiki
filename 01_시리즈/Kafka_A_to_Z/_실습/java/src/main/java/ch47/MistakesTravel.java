package ch47;

import static lab.Lab.*;
import static lab.Sites.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.ConfigResource;

/** main에서 한 실수가 dr까지 가는지 하나씩 봐요. 복제본은 고장에는 강하지만 실수를 되돌려 주지는 않아요. */
public class MistakesTravel {
    static boolean there(String topic) { try (var a = adminAt(DR)) { return a.listTopics().names().get(10, TimeUnit.SECONDS).contains(topic); } catch (Exception e) { return false; } }
    static String keep(String site, String topic) throws Exception { var r = new ConfigResource(ConfigResource.Type.TOPIC, topic); try (var a = adminAt(site)) { return a.describeConfigs(List.of(r)).all().get(10, TimeUnit.SECONDS).get(r).get("retention.ms").value(); } }
    static void row(String did, String result) { say("%s%s", wide(did, 38), result); }

    public static void main(String[] args) throws Exception {
        String topic = topic("oops", 1); var tp = new TopicPartition(topic, 0); var res = new ConfigResource(ConfigResource.Type.TOPIC, topic);
        try (var p = producer(); var admin = admin()) {
            for (int i = 1; i <= 5; i++) send(p, topic, 0, "A:R" + i, "E" + i + ",200");
            await(60, "베끼기", () -> endAt(DR, topic) == 5);
            say("%s%s", wide("main에서 한 일", 38), "dr에서는");
            send(p, topic, 0, "A:R6", "E6,20000"); await(20, "틀린 것도", () -> endAt(DR, topic) == 6);
            row("금액을 틀리게 보냄(E6, 20,000점)", "그대로 옴: " + allAt(DR, topic).getLast().value());
            admin.incrementalAlterConfigs(Map.of(res, List.of(new AlterConfigOp(new ConfigEntry("retention.ms", "3600000"), AlterConfigOp.OpType.SET)))).all().get(10, TimeUnit.SECONDS);
            await(30, "설정", () -> keep(DR, topic).equals("3600000")); row("보관 기간을 7일에서 1시간으로 줄임", "그대로 옴: retention.ms=" + keep(DR, topic));
            admin.deleteRecords(Map.of(tp, RecordsToDelete.beforeOffset(3))).all().get(10, TimeUnit.SECONDS); Thread.sleep(4000);
            row("앞의 세 건을 지움(delete-records)", "남아 있음: " + allAt(DR, topic).size() + "건");
            admin.deleteTopics(List.of(topic)).all().get(10, TimeUnit.SECONDS); Thread.sleep(6000);
            row("토픽을 통째로 지움", there(topic) ? "남아 있음: " + allAt(DR, topic).size() + "건" : "함께 지워짐");
        }
    }
}

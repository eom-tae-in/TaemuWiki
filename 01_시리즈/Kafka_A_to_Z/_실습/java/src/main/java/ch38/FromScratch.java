package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.admin.RecordsToDelete;
import org.apache.kafka.common.TopicPartition;

/** 앱 이름을 바꾸면 처음부터 다시 세요. 그런데 입력 토픽의 앞이 이미 지워졌다면? */
public class FromScratch {
    public static void main(String[] args) throws Exception {
        String topic = topic("returns", 1);
        try (var p = producer()) { for (int i = 1; i <= 10; i++) send(p, topic, 0, "U1", "E" + i); }
        String app = group("count");
        try (var s = run(Counter.topology(topic), app)) { await(20, "세기", () -> caught(app, topic)); say("%s U1 %s번", wide("처음 앱", 40), store(s, "by-rider").get("U1")); }
        try (var admin = admin()) { admin.deleteRecords(Map.of(new TopicPartition(topic, 0), RecordsToDelete.beforeOffset(6))).all().get(); }    // 보관 기간이 지난 셈이에요
        say("입력 토픽의 앞 6건이 보관 기간이 지나 지워짐");
        try (var s = run(Counter.topology(topic), app, "state.dir", Counter.dir(app + "-new"))) { say("%s U1 %s번", wide("같은 앱을 새 서버에서(변경 기록으로)", 40), store(s, "by-rider").get("U1")); }
        String app2 = group("count-v2");
        // #region earliest
        try (var s = run(Counter.topology(topic), app2,             // 새 이름, 새 그룹
                "auto.offset.reset", "earliest")) {                 // 처음부터 읽어요
            await(20, "세기", () -> caught(app2, topic));
            say("%s U1 %s번", wide("이름을 바꾼 앱(입력 토픽으로)", 40),
                    store(s, "by-rider").get("U1"));
        }
        // #endregion
    }
}

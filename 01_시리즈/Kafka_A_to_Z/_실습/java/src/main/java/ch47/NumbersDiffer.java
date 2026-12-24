package ch47;

import static lab.Lab.*;
import static lab.Sites.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** 같은 사건인데 두 클러스터에서 번호가 달라요. main에서 저장한 번호를 dr에서 그대로 쓰면 어떻게 되는지 봐요. */
public class NumbersDiffer {
    static int id(ConsumerRecord<String, String> r) { return Integer.parseInt(r.value().split(",")[0].substring(1)); }

    /** 그 위치부터 읽으면, 아직 안 한 것(done보다 큰 것) 가운데 빠뜨린 것과 이미 한 것을 또 읽은 것 */
    static void from(String how, String topic, long offset, int done, int last) throws Exception {
        long end = endAt(DR, topic); var got = allAt(DR, topic).stream().filter(r -> r.offset() >= offset).toList();
        long missed = java.util.stream.IntStream.rangeClosed(done + 1, last).filter(i -> got.stream().noneMatch(r -> id(r) == i)).count(), again = got.stream().filter(r -> id(r) <= done).count();
        say("%s%s%s%s", wide(how, 34), wide(offset + (offset > end ? " (끝 너머)" : ""), 16), wide(missed + "건", 12), again + "건");
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("numbers", 1), group = group("rewards"); var tp = new TopicPartition(topic, 0);
        try (var p = producer("transactional.id", topic); var admin = admin()) {
            copying(false); p.initTransactions(); int n = 0;                   // 베끼기는 앞부분이 지워진 뒤에 시작해요
            for (int t = 0; t < 30; t++) { p.beginTransaction(); for (int i = 0; i < 10; i++) { n++; send(p, topic, 0, "A:R" + n, "E" + n + ",200"); } p.commitTransaction(); if (t == 9) admin.deleteRecords(Map.of(tp, RecordsToDelete.beforeOffset(105))).all().get(10, TimeUnit.SECONDS); }
            copying(true); await(60, "베끼기", () -> !allAtOrEmpty(topic).isEmpty() && id(allAtOrEmpty(topic).getLast()) == 300);
            var here = all(topic); var there = allAt(DR, topic);
            say("%s%s%s", wide("사건", 10), wide("main의 번호", 14), "dr의 번호");
            for (int e : new int[] {100, 200, 300}) say("%s%s%s", wide("E" + e, 10), wide(here.stream().filter(r -> id(r) == e).findFirst().get().offset(), 14), there.stream().filter(r -> id(r) == e).findFirst().get().offset());
            // 보상 그룹은 E200까지 끝내고 main에 위치를 저장했어요
            long next = here.stream().filter(r -> id(r) == 201).findFirst().get().offset();
            admin.alterConsumerGroupOffsets(group, Map.of(tp, new OffsetAndMetadata(next))).all().get(10, TimeUnit.SECONDS);
            await(60, "위치 옮겨 적기", () -> savedAt(DR, group, topic) != null); Thread.sleep(3000);
            say("%nE200까지 끝낸 보상 그룹. main에 저장한 위치 %d", next);
            say("%s%s%s%s", wide("dr에서 시작하는 위치", 34), wide("번호", 16), wide("빠뜨림", 12), "다시 읽음");
            from("main의 번호를 그대로", topic, next, 200, 300);
            from("MirrorMaker 2가 바꿔 적은 위치", topic, savedAt(DR, group, topic), 200, 300);
            // #region time
            // 번호를 모르면 시각으로 찾아요. 레코드의 시각은 베껴도 그대로예요
            var done = here.stream().filter(r -> r.offset() < next).toList();
            long when = done.getLast().timestamp() - 200;             // 0.2초 앞
            try (var c = consumerAt(DR, null)) {
                long start = c.offsetsForTimes(Map.of(tp, when)).get(tp).offset();
                from("마지막으로 끝낸 시각의 조금 앞", topic, start, 200, 300);
            }
            // #endregion
        }
    }
    static List<ConsumerRecord<String, String>> allAtOrEmpty(String topic) { try { return allAt(DR, topic); } catch (Exception notYet) { return List.of(); } }
}

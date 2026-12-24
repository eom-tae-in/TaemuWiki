package ch17;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import lab.Proxy;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** 실패한 예전 비동기 커밋을 뒤늦게 다시 보내면 저장한 위치가 뒤로 가요. PROXY=1로 켠 브로커가 필요해요. */
public class LateRetry {
    public static void main(String[] args) throws Exception { run(false); run(true); }

    static void run(boolean careful) throws Exception {
        String topic = topic("late-retry", 1), group = group("late-retry");
        var tp = new TopicPartition(topic, 0);
        try (var p = producer()) { for (int i = 0; i < 10; i++) send(p, topic, 0, "A:R" + i, "E" + i); }
        var diary = new ArrayList<String>();
        try (var proxy = new Proxy(); var c = consumer(group, "bootstrap.servers", Proxy.BS)) {
            proxy.commit = n -> n == 1 ? Proxy.Do.REFUSE : Proxy.Do.PASS;            // 첫 커밋만 "지금은 안 돼요"라고 답해요
            c.assign(List.of(tp)); take(c, 10);
            var latest = new AtomicInteger();
            commit(c, tp, 5, careful, latest, diary); commit(c, tp, 10, careful, latest, diary);
            for (int i = 0; i < 10; i++) c.poll(Duration.ofMillis(100));
        }
        say("%s", careful ? "더 나중 커밋이 없을 때만 다시 보내기" : "실패하면 무조건 다시 보내기");
        for (String d : diary) say("  %s", d);
        long saved = saved(group, topic, 0);
        say("  마지막에 저장한 위치 %d, 다시 켜면 또 처리할 것 %d건", saved, 10 - saved);
    }

    // #region retry
    static void commit(KafkaConsumer<?, ?> c, TopicPartition tp, long next,
                       boolean careful, AtomicInteger latest, List<String> diary) {
        int mine = latest.incrementAndGet();                    // 이 커밋의 순번
        c.commitAsync(Map.of(tp, new OffsetAndMetadata(next)), (offsets, error) -> {
            diary.add(next + (error == null ? " 저장됨" : " 실패: " + name(error)));
            if (!(error instanceof RetriableCommitFailedException)) return;
            if (careful && mine != latest.get()) return;        // 더 나중 커밋이 이미 나갔어요
            commit(c, tp, next, careful, latest, diary);
        });
    }
    // #endregion
    static String name(Exception e) { return e.getClass().getSimpleName(); }
}

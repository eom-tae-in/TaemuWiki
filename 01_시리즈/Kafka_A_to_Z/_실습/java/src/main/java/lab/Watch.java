package lab;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;

/** 소비자 그룹을 밖에서 지켜봐요. 그룹의 앱이 죽어 있어도 볼 수 있어요. */
public final class Watch implements AutoCloseable {
    /** 파티션 하나를 본 결과. age는 저장한 위치에 있는 레코드의 나이(밀리초)예요. 밀린 것이 없으면 0이에요. */
    public record Row(int partition, long start, long saved, long end, long age) {
        public long lag() { return end - saved; }
    }

    private final Admin admin = admin();
    private final KafkaConsumer<String, String> peek = consumer(null, "max.poll.records", 1, "fetch.max.wait.ms", 50);

    /** 그룹이 저장한 위치마다 앞의 끝, 뒤의 끝, 가장 오래 기다린 레코드의 나이를 봐요. */
    public List<Row> look(String group, String topic) throws Exception {
        var saved = admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get(10, TimeUnit.SECONDS);
        var starts = new HashMap<TopicPartition, OffsetSpec>(); var ends = new HashMap<TopicPartition, OffsetSpec>();
        for (var t : saved.keySet()) if (t.topic().equals(topic)) { starts.put(t, OffsetSpec.earliest()); ends.put(t, OffsetSpec.latest()); }
        var first = admin.listOffsets(starts).all().get(10, TimeUnit.SECONDS); var last = admin.listOffsets(ends).all().get(10, TimeUnit.SECONDS);
        var out = new ArrayList<Row>();
        for (var t : starts.keySet().stream().sorted(Comparator.comparing(TopicPartition::partition)).toList()) {
            long s = saved.get(t).offset(), e = last.get(t).offset();
            out.add(new Row(t.partition(), first.get(t).offset(), s, e, s < e ? age(t, s) : 0));
        }
        return out;
    }

    // #region age
    /** 저장한 위치에서 한 건만 읽어요. 그룹에 들지 않고, 커밋도 하지 않아요. */
    private long age(TopicPartition t, long offset) {
        peek.assign(List.of(t));
        peek.seek(t, offset);                              // 그룹이 다음에 읽을 자리
        for (int i = 0; i < 20; i++)
            for (var r : peek.poll(Duration.ofMillis(100)))
                return System.currentTimeMillis() - r.timestamp();
        return 0;                                          // 표시만 남아 있는 때
    }
    // #endregion

    @Override public void close() { peek.close(); admin.close(); }
}

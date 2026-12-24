package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.state.*;

/** 저장소에 바로 물어봐요. 다른 서버가 맡은 손님을 물으면 오류가 아니라 "없음"이 와요. */
public class AskStore {
    public static void main(String[] args) throws Exception {
        String topic = topic("returns", 2), app = group("ask");
        try (var p = producer()) { for (int i = 0; i < 30; i++) send(p, topic, null, "U" + i % 10, "E" + i); }
        try (var a = new KafkaStreams(Counter.topology(topic), settings(app, "state.dir", Counter.dir(app + "-a"), "application.server", "127.0.0.1:8081"));
             var b = new KafkaStreams(Counter.topology(topic), settings(app, "state.dir", Counter.dir(app + "-b"), "application.server", "127.0.0.1:8082"))) {
            a.start(); b.start();
            await(40, "나눠 맡기", () -> a.metadataForLocalThreads().stream().mapToInt(m -> m.activeTasks().size()).sum() == 1 && b.metadataForLocalThreads().stream().mapToInt(m -> m.activeTasks().size()).sum() == 1
                    && a.state() == KafkaStreams.State.RUNNING && b.state() == KafkaStreams.State.RUNNING && caught(app, topic) && sum(a, "by-rider") + sum(b, "by-rider") == 30);
            say("%s%s%s%s", wide("손님", 8), wide("8081에 물음", 14), wide("8082에 물음", 14), "누가 맡았나");
            for (String rider : new String[] {"U1", "U2", "U3", "U99"}) {
                // #region where
                var where = a.queryMetadataForKey(
                        "by-rider", rider, Serdes.String().serializer());
                int port = where.activeHost().port();       // 이 주소로 다시 물어요
                // #endregion
                say("%s%s%s%s", wide(rider, 8), wide(store(a, "by-rider").get(rider), 14), wide(store(b, "by-rider").get(rider), 14), port);
            }
        }
    }
}

import java.util.*;
import org.apache.kafka.common.serialization.*;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

public class StreamsProbe {
    public static void main(String[] args) throws Exception {
        var builder = new StreamsBuilder();
        // #region count
        builder.stream("returns", Consumed.with(Serdes.String(), Serdes.String()))
                .groupByKey()
                .count(Materialized.as("by-ride"));
        // #endregion
        var cfg = new Properties();
        cfg.put("application.id", "lab06-count");
        cfg.put("bootstrap.servers", "127.0.0.1:1");
        cfg.put("default.key.serde", Serdes.StringSerde.class.getName());
        cfg.put("default.value.serde", Serdes.StringSerde.class.getName());
        var dir = java.nio.file.Files.createTempDirectory("lab06-streams");
        dir.toFile().deleteOnExit();                 // 세던 값을 두는 폴더. 끝나면 지워요
        cfg.put("state.dir", dir.toString());
        try (var test = new TopologyTestDriver(builder.build(), cfg)) {
            var input = test.createInputTopic("returns",
                    new StringSerializer(), new StringSerializer());
            // #region feed
            input.pipeInput("A:R1", "E1");
            input.pipeInput("A:R1", "E2");
            input.pipeInput("B:R1", "E3");
            // #endregion
            var store = test.<String,Long>getTimestampedKeyValueStore("by-ride");
            if (!Long.valueOf(2L).equals(store.get("A:R1").value())
                    || !Long.valueOf(1L).equals(store.get("B:R1").value()))
                throw new AssertionError();
            System.out.println("records A:R1=2 B:R1=1");
        }
    }
}

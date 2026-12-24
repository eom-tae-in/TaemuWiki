package ch31;

import static lab.Lab.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.*;
import lab.Ledger;
import org.junit.jupiter.api.Test;

/** 두 일 사이에서 프로세스를 진짜로 끝내고 다시 켜요. */
class KillTest {
    // #region kill
    @Test void 사이에서_죽어도_한_번_지급된다() throws Exception {
        String topic = topic("kill", 1), group = group("kill");
        try (var p = producer(); var ledger = new Ledger(true)) {
            send(p, topic, 0, "A:R1", "E1");
            for (boolean halt : List.of(true, false))
                child(halt, topic, group, ledger.file.toString()).waitFor();
            assertEquals(1, ledger.rows().size());
        }
    }
    // #endregion
    static Process child(boolean halt, String... args) throws Exception {
        var all = new ArrayList<>(List.of("java", "-XX:TieredStopAtLevel=1", "-Djava.io.tmpdir=" + System.getProperty("java.io.tmpdir"), "-Dhalt=" + halt, "-Dbug=" + System.getProperty("bug", ""), "-cp", System.getProperty("java.class.path"), KillTest.class.getName()));
        all.addAll(List.of(args));
        return new ProcessBuilder(all).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    }
    public static void main(String[] a) throws Exception {
        try (var c = consumer(a[1]); var ledger = new Ledger(Path.of(a[2]))) {
            c.assign(List.of(new org.apache.kafka.common.TopicPartition(a[0], 0)));
            for (var r : during(c, 1500)) Granting.handle(c, r.key(), ledger);
        }
    }
}

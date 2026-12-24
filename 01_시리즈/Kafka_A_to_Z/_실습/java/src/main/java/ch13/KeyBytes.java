package ch13;

import static lab.Lab.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.zip.CRC32;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.clients.producer.internals.BuiltInPartitioner;
import org.apache.kafka.common.serialization.*;

/** A06: 키의 글자가 아니라 바이트가 파티션을 정해요. 미리 계산한 값과 브로커가 돌려준 값을 견줘요. */
public class KeyBytes {
    public static void main(String[] args) throws Exception {
        String topic = topic("key-bytes", 3);
        for (String key : List.of("A:B17", "A:R1", "B:B17")) {
            show(topic, key, "UTF-8 ", k -> k.getBytes(StandardCharsets.UTF_8));
            show(topic, key, "UTF-16", k -> k.getBytes(StandardCharsets.UTF_16BE));
            show(topic, key, "JSON  ", k -> ('"' + k + '"').getBytes(StandardCharsets.UTF_8));
        }
    }

    static void show(String topic, String key, String how, Function<String, byte[]> bytes) throws Exception {
        byte[] raw = bytes.apply(key);
        // #region guess
        int guess = BuiltInPartitioner.partitionForKey(raw, 3);            // murmur2(바이트) % 파티션 수
        // #endregion
        try (var producer = new KafkaProducer<>(config(), new ByteArraySerializer(), new StringSerializer())) {
            int real = producer.send(new ProducerRecord<>(topic, raw, "E")).get().partition();
            var hex = HexFormat.of().formatHex(raw);
            say("%-5s  %s  %-20s  계산 %d, 실제 %d", key, how, hex.length() > 20 ? hex.substring(0, 18) + "…" : hex, guess, real);
            check(guess == real, "계산이 달라요");
        }
    }
}

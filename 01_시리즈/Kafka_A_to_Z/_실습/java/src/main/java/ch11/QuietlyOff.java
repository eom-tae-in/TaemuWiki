package ch11;

import static lab.Lab.*;

import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.config.ConfigException;

/** 멱등은 어긋나는 값을 함께 적으면 조용히 꺼져요. 직접 켜 두면 시작할 때 알려 줘요. */
public class QuietlyOff {
    public static void main(String[] args) {
        // #region off
        show("아무것도 안 적음", Map.of());
        show("acks=1", Map.of("acks", "1"));
        show("retries=0", Map.of("retries", 0));
        show("동시에 6개", Map.of("max.in.flight.requests.per.connection", 6));
        show("acks=1, 멱등 직접 켬", Map.of("acks", "1", "enable.idempotence", true));
        // #endregion
    }

    static void show(String name, Map<String, Object> settings) {
        try { say("%s → 멱등 %s", name, new ProducerConfig(config(settings)).getBoolean("enable.idempotence") ? "켜짐" : "꺼짐"); }
        catch (ConfigException e) { say("%s → 시작 실패\n  %s", name, e.getMessage().split("\\. ")[0].replace(", ", ",\n  ")); }
    }

    static Map<String, Object> config(Map<String, Object> settings) {
        var all = new java.util.HashMap<String, Object>(settings);
        all.put("bootstrap.servers", BS); all.put("key.serializer", org.apache.kafka.common.serialization.StringSerializer.class); all.put("value.serializer", org.apache.kafka.common.serialization.StringSerializer.class);
        return all;
    }
}

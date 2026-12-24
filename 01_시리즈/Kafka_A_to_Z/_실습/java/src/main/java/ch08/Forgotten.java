package ch08;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 세 건 가운데 둘째만 실패해요. 결과를 안 보는 코드와 보는 코드를 견줘요. */
public class Forgotten {
    public static void main(String[] args) throws Exception {
        String topic = topic("forgotten", 1, "max.message.bytes=500");
        var returns = new LinkedHashMap<String, String>();
        returns.put("E1", "사진 없음"); returns.put("E2", "사진 ".repeat(300)); returns.put("E3", "사진 없음");
        try (var producer = producer("linger.ms", 0)) {
            returns.forEach((id, body) -> producer.send(new ProducerRecord<>(topic, id, body)));
            producer.flush();
            say("결과를 안 봄 → 보냈다고 믿는 것 %s, 실제로 저장된 것 %s", returns.keySet(), all(topic).stream().map(r -> r.key()).toList());

            // #region look
            var sent = new LinkedHashMap<String, Future<?>>();
            returns.forEach((id, body) ->
                    sent.put(id, producer.send(new ProducerRecord<>(topic, id, body))));
            for (var one : sent.entrySet())
                try { one.getValue().get(5, TimeUnit.SECONDS); }
                catch (ExecutionException e) {
                    say("%s 실패: %s",
                            one.getKey(), e.getCause().getClass().getSimpleName());
                }
            // #endregion
        }
    }
}

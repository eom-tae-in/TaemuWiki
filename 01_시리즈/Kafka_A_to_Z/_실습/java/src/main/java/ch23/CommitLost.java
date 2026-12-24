package ch23;

import static lab.Lab.*;

import java.util.*;
import lab.Proxy;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.TimeoutException;

/** 확정 요청은 브로커가 받았는데 답이 안 와요. 이때 무엇을 해도 되는지 봐요. PROXY=1로 켠 브로커가 필요해요. */
public class CommitLost {
    public static void main(String[] args) throws Exception {
        String topic = topic("commit-lost", 1);
        try (var warm = producer("transactional.id", topic)) { warm.initTransactions(); }        // 담당 브로커의 준비를 먼저 끝내요
        try (var proxy = new Proxy(); var tx = producer("bootstrap.servers", Proxy.BS, "transactional.id", topic, "max.block.ms", 1000, "request.timeout.ms", 3000, "delivery.timeout.ms", 3000, "linger.ms", 0)) {
            tx.initTransactions(); tx.beginTransaction(); tx.send(new ProducerRecord<>(topic, "A:R1", "200점")).get();
            proxy.endTxn = n -> n == 1 ? Proxy.Do.DROP_RESPONSE : Proxy.Do.PASS;
            say("commitTransaction → %s", Fenced.tryIt(tx::commitTransaction));
            say("  이때 확정된 것만 읽으면 %s", all(topic, "isolation.level", "read_committed").stream().map(ConsumerRecord::value).toList());
            say("abortTransaction → %s", Fenced.tryIt(tx::abortTransaction));
            // #region again
            int tries = 0;
            while (true) try { tries++; tx.commitTransaction(); break; }
                         catch (TimeoutException stillUnknown) { }         // 같은 확정을 다시 물어요
            // #endregion
            say("commitTransaction을 되풀이 → %d번 더 불러 됨", tries);
        }
        say("  마지막에 확정된 것만 읽으면 %s", all(topic, "isolation.level", "read_committed").stream().map(ConsumerRecord::value).toList());
    }
}

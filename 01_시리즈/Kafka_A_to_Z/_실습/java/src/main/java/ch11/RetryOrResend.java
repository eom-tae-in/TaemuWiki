package ch11;

import static lab.Lab.*;

import java.util.concurrent.*;
import lab.Proxy;
import lab.Proxy.Do;
import org.apache.kafka.clients.producer.*;

/** D01: 저장은 됐는데 답이 끊긴 순간, 누가 다시 보내느냐에 따라 줄 수가 달라요. */
public class RetryOrResend {
    public static void main(String[] args) throws Exception {
        try (var proxy = new Proxy()) {
            auto(proxy, false);
            auto(proxy, true);
            byHand(proxy);
        }
        // 답이 끊기지 않아도, 앱이 두 번 부르면 두 줄이에요
        String topic = topic("twice", 1);
        try (var producer = producer("enable.idempotence", "true")) {
            var first = send(producer, topic, 0, "A:R1", "E1"); var second = send(producer, topic, 0, "A:R1", "E1");
            say("send를 두 번 부름, 멱등 켬 → 오프셋 %d과 %d, 저장된 줄 %d", first.offset(), second.offset(), end(topic, 0));
        }
    }

    static void auto(Proxy proxy, boolean idempotent) throws Exception {
        String topic = topic("auto", 1);
        proxy.seen.set(0); proxy.produce = n -> n == 1 ? Do.CUT_AFTER_WRITE : Do.PASS;      // 첫 답만 끊어요
        try (var producer = producer("bootstrap.servers", Proxy.BS, "enable.idempotence", idempotent, "linger.ms", 0)) {
            var where = producer.send(new ProducerRecord<>(topic, "A:R1", "E1")).get();
            say("라이브러리의 재시도, 멱등 %s → 요청 %d번, 성공(오프셋 %d), 저장된 줄 %d", idempotent ? "켬" : "끔", proxy.seen.get(), where.offset(), end(topic, 0));
        }
    }

    static void byHand(Proxy proxy) throws Exception {
        String topic = topic("by-hand", 1);
        proxy.seen.set(0); var failed = new java.util.concurrent.atomic.AtomicBoolean();
        proxy.produce = n -> failed.get() ? Do.PASS : Do.DROP_RESPONSE;      // 앱이 포기할 때까지 답을 끊어요
        // #region resend
        try (var producer = producer("bootstrap.servers", Proxy.BS,
                "enable.idempotence", "true", "linger.ms", 0,
                "request.timeout.ms", 700, "delivery.timeout.ms", 1000)) {
            var record = new ProducerRecord<>(topic, "A:R1", "E1");
            try { producer.send(record).get(); }
            catch (ExecutionException e) {                       // "실패했으니 다시"
                failed.set(true); // 기록
                producer.send(record).get();
            }
        }
        // #endregion
        say("앱이 다시 send, 멱등 켬 → 요청 %d번, 저장된 줄 %d", proxy.seen.get(), end(topic, 0));
    }
}

package ch11;

import static lab.Lab.*;

import lab.Proxy;
import lab.Proxy.Do;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 앞의 요청만 거절당한 사이에 뒤의 요청이 먼저 저장돼요. */
public class OrderSwap {
    public static void main(String[] args) throws Exception {
        try (var proxy = new Proxy()) {
            run(proxy, "멱등 끔, 동시에 5개까지", "enable.idempotence", "false", "max.in.flight.requests.per.connection", 5);
            run(proxy, "멱등 끔, 한 번에 1개만", "enable.idempotence", "false", "max.in.flight.requests.per.connection", 1);
            run(proxy, "멱등 켬, 동시에 5개까지", "enable.idempotence", "true", "max.in.flight.requests.per.connection", 5);
            firstEver(proxy);
        }
    }

    /** 브로커가 이 프로듀서를 아직 한 번도 못 본 때에 첫 요청이 거절되면 어떻게 되는지 봐요. */
    static void firstEver(Proxy proxy) throws Exception {
        String topic = topic("swap-first", 1);
        proxy.seen.set(0);
        proxy.produce = n -> n == 1 ? Do.REFUSE_LATE : Do.PASS;
        try (var producer = producer("bootstrap.servers", Proxy.BS, "linger.ms", 0, "batch.size", 0, "request.timeout.ms", 1000, "delivery.timeout.ms", 3000)) {
            var first = producer.send(new ProducerRecord<>(topic, "A:B17", "8 대여 중"));
            var second = producer.send(new ProducerRecord<>(topic, "A:B17", "9 반납됨"));
            say("멱등 켬, 맨 처음 요청이 거절됨 → 뒤의 것: 오프셋 %d, 앞의 것: %s, 요청 %s번", second.get().offset(), why(first), proxy.seen.get() > 10 ? "10번 넘게" : proxy.seen.get());
        }
        say("  저장된 순서 %s", all(topic).stream().map(r -> r.value()).toList());
    }
    static String why(java.util.concurrent.Future<?> f) throws Exception {
        try { f.get(); return "성공"; } catch (java.util.concurrent.ExecutionException e) { return e.getCause().getClass().getSimpleName(); }
    }

    static void run(Proxy proxy, String name, Object... settings) throws Exception {
        String topic = topic("swap", 1);
        proxy.seen.set(0);
        proxy.produce = n -> n == 2 ? Do.REFUSE_LATE : Do.PASS;            // 둘째 요청에만 "지금은 안 돼요"
        var config = new java.util.ArrayList<Object>(java.util.List.of("bootstrap.servers", Proxy.BS, "linger.ms", 0, "batch.size", 0)); config.addAll(java.util.List.of(settings));
        try (var producer = producer(config.toArray())) {
            producer.send(new ProducerRecord<>(topic, "A:B17", "7 대여 가능")).get();
            // #region two
            producer.send(new ProducerRecord<>(topic, "A:B17", "8 대여 중"));
            producer.send(new ProducerRecord<>(topic, "A:B17", "9 반납됨"));
            // #endregion
            producer.flush();
        }
        say("%s → 저장된 순서 %s", name, all(topic).stream().map(r -> r.value()).toList());
    }
}

package ch10;

import static lab.Lab.*;

import java.util.concurrent.ExecutionException;
import lab.Proxy;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 브로커가 대답하지 않는데 계속 보내면 기다리는 자리(buffer.memory)가 차요. */
public class BufferFull {
    public static void main(String[] args) throws Exception {
        String topic = topic("buffer", 1);
        try (var proxy = new Proxy(); var producer = producer("bootstrap.servers", Proxy.BS, "buffer.memory", 100_000, "max.block.ms", 1000, "delivery.timeout.ms", 60_000)) {
            producer.partitionsFor(topic);
            proxy.produce = n -> Proxy.Do.DROP_REQUEST;
            String oneKb = "x".repeat(1000);
            for (int i = 1; ; i++) {
                long t0 = System.nanoTime();
                var future = producer.send(new ProducerRecord<>(topic, "k", oneKb));
                double ms = (System.nanoTime() - t0) / 1e6;
                if (!future.isDone()) continue;
                say("%d건까지는 send가 바로 돌아왔어요", i - 1);
                try { future.get(); } catch (ExecutionException e) { say("%d번째 send는 %.1f초 동안 멈췄다가 %s", i, ms / 1000, e.getCause().getClass().getSimpleName()); }
                Runtime.getRuntime().halt(0);
            }
        }
    }
}

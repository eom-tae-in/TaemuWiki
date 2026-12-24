package message;

import bike.reward.*;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.*;
import java.util.function.Function;

/** 소비자를 다른 스레드에서 돌려요. 오류가 나면 닫을 때 알려요. */
public class Running implements AutoCloseable {
    private final ExecutorService thread = Executors.newSingleThreadExecutor();
    private final Future<?> loop;
    private volatile boolean stop;

    public Running(Lane lane, ConsumerFactory<String, String> kafka, RewardReader reader, Function<RewardEvent, ?> desk, TransactionTemplate tx, RewardWorker.Order order) {
        loop = thread.submit(() -> {
            try (var consumer = kafka.createConsumer(lane.group, null)) {
                consumer.subscribe(List.of(lane.topic));
                var worker = new RewardWorker(consumer, reader, desk, tx, Crash.none(), order);
                while (!stop) worker.pollOnce();
            }
        });
    }
    @Override public void close() throws Exception {
        stop = true;
        try { loop.get(10, TimeUnit.SECONDS); } finally { thread.shutdownNow(); }
    }
}

package message.ch30;

import bike.reward.*;
import message.*;
import org.springframework.boot.SpringApplication;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;

/** 메시지 하나를 보내고 끝까지 처리될 때까지 걸린 시간을 재요. 조용할 때와 CPU가 바쁠 때를 견줘요. */
public class WaitCost {
    static final int ROUNDS = 20;

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        var spring = new SpringApplication(MessageApp.class, Containers.class);
        try (var app = spring.run()) {
            var jdbc = app.getBean(JdbcClient.class);
            var tx = new TransactionTemplate(app.getBean(PlatformTransactionManager.class));
            ProducerFactory<String, String> producers = app.getBean(ProducerFactory.class);
            ConsumerFactory<String, String> consumers = app.getBean(ConsumerFactory.class);
            var reader = app.getBean(RewardReader.class);
            var desk = app.getBean(RewardDesk.class);
            for (int warm = 0; warm < 5; warm++) once(jdbc, producers, consumers, reader, desk, tx);
            for (boolean busy : new boolean[]{false, true}) {
                var stop = new AtomicBoolean();
                var burners = busy ? burn(stop, Runtime.getRuntime().availableProcessors() * 8) : List.<Thread>of();
                long[] ms = IntStream.range(0, ROUNDS).mapToLong(i -> once(jdbc, producers, consumers, reader, desk, tx)).sorted().toArray();
                stop.set(true);
                for (Thread t : burners) t.join();
                System.out.printf("%s 가장 빠름 %4dms, 가운데 %4dms, 가장 느림 %4dms%n", busy ? "CPU가 바쁠 때:" : "조용할 때:    ", ms[0], ms[ROUNDS / 2], ms[ROUNDS - 1]);
                for (int sleep : new int[]{100, 300, 1_000, 3_000}) System.out.printf("  %,5dms를 자면 %2d번 중 %2d번 너무 일찍 봄%n", sleep, ROUNDS, Arrays.stream(ms).filter(t -> t > sleep).count());
            }
        }
    }

    static long once(JdbcClient jdbc, ProducerFactory<String, String> producers, ConsumerFactory<String, String> consumers, RewardReader reader, RewardDesk desk, TransactionTemplate tx) {
        try (var lane = new Lane(producers)) {
            Wallet.seed(jdbc);
            lane.send("U1", Lane.event("E1", "R1", 200));
            long start = System.nanoTime();
            try (var worker = new Running(lane, consumers, reader, desk::receive, tx, RewardWorker.Order.DB_먼저)) {
                while (Wallet.points(jdbc) != 1_200) Thread.sleep(5);
                return (System.nanoTime() - start) / 1_000_000;
            }
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    static List<Thread> burn(AtomicBoolean stop, int n) {
        return IntStream.range(0, n).mapToObj(i -> new Thread(() -> { double x = 1; while (!stop.get()) x = Math.sin(x) + 1; })).peek(Thread::start).toList();
    }
}

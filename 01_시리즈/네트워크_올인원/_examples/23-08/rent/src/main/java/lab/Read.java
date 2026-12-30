package lab;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.context.annotation.*;
import org.springframework.kafka.annotation.*;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.ExponentialBackOff;
import org.springframework.util.backoff.FixedBackOff;

/** 대여 글을 읽어 포인트를 쌓아요. --read=방법 을 줄 때만 켜져요.
 *  plain 아무것도 안 정함, wait 1초부터 늘려 가며 끝없이, dlt 두 번 더 해 보고 rentals-dlt로, topic 실패한 글만 다른 토픽에서 다시
 *  --down=3 을 주면 첫 글부터 3초 동안 DB가 죽은 척해요 */
@Configuration
@ConditionalOnProperty("read")
class Read {
    static long start = 0;
    static final Map<String, Integer> tries = new TreeMap<>(); static final AtomicInteger done = new AtomicInteger();
    static synchronized void work(String s, int down) {
        if (start == 0) start = System.nanoTime();
        double now = (System.nanoTime() - start) / 1e9; int n = tries.merge(s, 1, Integer::sum);
        boolean bad = s.contains("고장") || now < down;
        if (down == 0) System.out.printf("%5.1f초  %s %d번째: %s%n", now, s, n, bad ? "실패" : "됨");
        if (bad) throw new IllegalStateException(down > 0 ? "DB에 연결할 수 없음" : "자전거 번호가 없음");
        done.incrementAndGet();
    }

    @Bean @ConditionalOnProperty(name = "read", havingValue = "wait")
    CommonErrorHandler waits() { return new DefaultErrorHandler(new ExponentialBackOff(1000, 2)); }        // 끝을 안 정하면 끝없이 해요

    @Bean @ConditionalOnProperty(name = "read", havingValue = "dlt")
    CommonErrorHandler dlt(KafkaTemplate<?, ?> kafka) { return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafka), new FixedBackOff(1000, 2)); }

    @Configuration @ConditionalOnExpression("!{'', 'topic'}.contains('${read:}')")
    static class Here {
        @Value("${down:0}") int down;
        @KafkaListener(topics = "${from:jobs}", groupId = "${group:point}") void read(String s) { work(s, down); }
    }

    @Configuration @ConditionalOnExpression("'${read:}' == 'topic'")
    static class There {
        @RetryableTopic(attempts = "3", backOff = @BackOff(delay = 1000, multiplier = 2), dltTopicSuffix = "-dead", numPartitions = "1", replicationFactor = "3")
        @KafkaListener(topics = "${from:jobs}", groupId = "${group:point}") void read(String s) { work(s, 0); }
        @DltHandler void dead(String s) { System.out.println("        " + s + ": jobs-dead로 감"); }
    }

    @Bean Thread report(@Value("${secs:12}") int secs) {
        return Thread.startVirtualThread(() -> { try { while (start == 0) Thread.sleep(50); Thread.sleep(secs * 1000L); } catch (InterruptedException e) { }
            System.out.printf("%d초 뒤: 처리한 글 %d개, 못 한 글 %s%n", secs, done.get(), tries.size() - done.get()); Runtime.getRuntime().halt(0); });
    }
}

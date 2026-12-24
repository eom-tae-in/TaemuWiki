package ch31;

import io.lettuce.core.api.StatefulConnection;
import lab.Lab;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.springframework.data.redis.connection.lettuce.LettucePoolingClientConfiguration;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 가상 스레드 14개가 연결 풀에서 함께 빌리면? Java 21에서는 모두 멈출 수 있어요. */
public class Pinned {
    /** 방식마다 프로세스를 따로 켜요. 멈추면 그 프로세스에서는 다시 볼 수 없으니까요. */
    public static class One {
        public static void main(String[] a) throws Exception {
            System.setProperty("jdk.virtualThreadScheduler.parallelism", "4");      // 코어 4개인 서버처럼
            int port = Integer.parseInt(a[0]); String how = a[1];
            var eight = new GenericObjectPoolConfig<StatefulConnection<?, ?>>(); eight.setMaxTotal(8);
            if (how.equals("limit")) eight.setMaxWait(Duration.ofMillis(300));
            var redis = new StringRedisTemplate(OneConnection.factory(port, LettucePoolingClientConfiguration.builder().poolConfig(eight).build()));
            redis.opsForValue().set("k", "v");
            var threads = how.equals("platform") ? Executors.newCachedThreadPool() : Executors.newVirtualThreadPerTaskExecutor();
            // #region rooms
            var gate = new Semaphore(how.equals("gate") ? 7 : 1_000);     // 풀보다 적게만 들여보내기
            var done = new AtomicInteger(); var refused = new AtomicInteger();
            for (int i = 0; i < 14; i++) {
                String room = "room:" + i;
                threads.submit(() -> {
                    gate.acquireUninterruptibly();
                    try { redis.opsForList().leftPop(room, Duration.ofSeconds(1)); done.incrementAndGet(); }
                    catch (Exception full) { refused.incrementAndGet(); }
                    finally { gate.release(); }
                });
            }
            // #endregion
            pause(5000);
            System.out.printf("5초 뒤 끝난 방 %d개, 못 빌린 방 %d개, 소식 없는 방 %d개%n", done.get(), refused.get(), 14 - done.get() - refused.get());
            System.out.flush(); Runtime.getRuntime().halt(0);
        }
    }
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            for (String[] how : new String[][]{{"platform", "보통 스레드"}, {"virtual", "가상 스레드"}, {"limit", "가상 스레드, 빌리기 0.3초까지"}, {"gate", "가상 스레드, 7개씩만 들여보냄"}})
                say("%s %s", pad(how[1] + ":", 34), ended(child(One.class, lab.port, how[0])).substring(3));
        }
    }
}

package lab;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.producer.*;

/** 자전거 100대가 저마다 잡음, 결제, 반납을 차례로 보내요. 일꾼 셋이 받아 처리한 차례를 자전거마다 봐요.  Order 키없음|키|키+풀 */
class Order {
    public static void main(String[] a) throws Exception {
        String topic = "events-" + (a[0].equals("키없음") ? "nokey" : a[0].equals("키") ? "key" : "pool"), steps[] = {"잡음", "결제", "반납"};
        try (var p = Deliver.producer(Map.of("batch.size", 0))) {                        // 모으지 않고 하나씩
            for (int bike = 1; bike <= 100; bike++) for (var s : steps)
                p.send(new ProducerRecord<>(topic, a[0].equals("키없음") ? null : "bike-" + bike, bike + " " + s));
        }
        var done = new ConcurrentHashMap<Integer, List<String>>(); var left = new CountDownLatch(300); var pool = Executors.newFixedThreadPool(8);
        for (int w = 0; w < 3; w++) Thread.ofPlatform().daemon().start(() -> {
            var in = Deliver.consumer("order-" + topic, "read_uncommitted"); in.subscribe(List.of(topic));
            while (true) for (var r : in.poll(Duration.ofMillis(200))) {
                Runnable job = () -> { var v = r.value().split(" ");
                    try { Thread.sleep(ThreadLocalRandom.current().nextInt(5)); } catch (InterruptedException e) { return; }      // 일마다 걸리는 시간이 달라요
                    done.computeIfAbsent(Integer.parseInt(v[0]), k -> Collections.synchronizedList(new ArrayList<>())).add(v[1]); left.countDown(); };
                if (a[0].equals("키+풀")) pool.submit(job); else job.run(); } });
        left.await(60, TimeUnit.SECONDS);
        long bad = done.values().stream().filter(l -> !l.equals(List.of(steps))).count();
        System.out.println(a[0] + ": 차례가 뒤섞인 자전거 " + bad + "대 / 100대"); System.exit(0);
    }
}

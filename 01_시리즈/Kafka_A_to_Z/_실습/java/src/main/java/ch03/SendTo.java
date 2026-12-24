package ch03;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;

/** 주소 하나로 붙어서 한 건을 보내 봐요. 경고 로그를 켜 둬서 어느 주소로 가려다 막혔는지 보여요. */
public class SendTo {
    public static void main(String[] args) throws Exception {
        String bootstrap = args[0], topic = args[1];
        if (System.getProperty("quiet") == null) System.setProperty("org.slf4j.simpleLogger.log.org.apache.kafka.clients.NetworkClient", "warn");
        var p = new Properties();
        p.put("bootstrap.servers", bootstrap);
        p.put("max.block.ms", "4000"); p.put("request.timeout.ms", "3000"); p.put("delivery.timeout.ms", "4000");
        p.put("reconnect.backoff.ms", "1500"); p.put("reconnect.backoff.max.ms", "1500");
        try (var producer = new KafkaProducer<>(p, new StringSerializer(), new StringSerializer())) {
            var sent = producer.send(new ProducerRecord<>(topic, "A:R1", "E1,200")).get(10, TimeUnit.SECONDS);
            System.out.println("보냄: 파티션 " + sent.partition() + ", 오프셋 " + sent.offset());
        } catch (ExecutionException e) {
            System.out.println("못 보냄: " + e.getCause().getClass().getSimpleName() + ": " + e.getCause().getMessage());
        }
    }
}

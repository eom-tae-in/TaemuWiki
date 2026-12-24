package ch40;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;

/** 손님용 문(브로커 리스너)과 컨트롤러용 문을 바꿔 두드려요. */
public class WrongDoor {
    public static void main(String[] args) throws Exception {
        String topic = topic("door", 1), ctrl = System.getenv("CTRL");
        try (var p = new KafkaProducer<>(Map.<String, Object>of("bootstrap.servers", ctrl, "max.block.ms", "5000"), new StringSerializer(), new StringSerializer())) {
            p.send(new ProducerRecord<>(topic, "A:R1", "E1")).get();
            say("프로듀서 → 컨트롤러 문: 됨");
        } catch (Exception e) { say("프로듀서 → 컨트롤러 문: %s%n  %s", root(e).getClass().getSimpleName(), root(e).getMessage()); }
        try (var a = Admin.create(Map.of("bootstrap.controllers", ctrl))) {
            say("관리 도구 → 컨트롤러 문(bootstrap.controllers): 활성 컨트롤러 %d번", a.describeMetadataQuorum().quorumInfo().get(10, TimeUnit.SECONDS).leaderId());
        } catch (Exception e) { say("관리 도구 → 컨트롤러 문: %s", root(e)); }
        try (var a = Admin.create(Map.of("bootstrap.servers", BS))) {
            say("관리 도구 → 브로커 문(bootstrap.servers): 활성 컨트롤러 %d번", a.describeMetadataQuorum().quorumInfo().get(10, TimeUnit.SECONDS).leaderId());
        }
    }
    static Throwable root(Throwable e) { while (e instanceof ExecutionException && e.getCause() != null) e = e.getCause(); return e; }
}

package ch07;

import static lab.Lab.*;

import org.apache.kafka.clients.producer.KafkaProducer;

/** 로그 정리를 금방 보려고 줄여 둔 설정과, 정리가 돌게 하는 도우미예요. */
final class Compact {
    static final String[] FAST = {"cleanup.policy=compact", "segment.ms=300", "min.cleanable.dirty.ratio=0.01"};

    /** 지금 쓰는 세그먼트는 정리하지 않아요. 새 세그먼트로 넘기려고 한 줄을 더 적어요. */
    static void roll(KafkaProducer<String, String> p, String topic) throws Exception {
        Thread.sleep(400);
        send(p, topic, 0, "roll", "새 세그먼트를 여는 줄");
    }
    private Compact() {}
}

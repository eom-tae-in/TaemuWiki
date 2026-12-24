package ch08;

import static lab.Lab.*;

import org.apache.kafka.clients.producer.ProducerRecord;

/** send가 돌아온 때, 콜백이 불린 때, get이 돌아온 때를 나란히 재요. 묶으려고 300ms를 기다리게 해 뒀어요. */
public class WhenDone {
    public static void main(String[] args) throws Exception {
        String topic = topic("when-done", 1);
        try (var producer = producer("linger.ms", 300)) {
            producer.partitionsFor(topic);                       // 안내장은 미리 받아 둬요
            var record = new ProducerRecord<>(topic, "A:R1", "E1");
            long t0 = System.nanoTime();
            // #region send
            var future = producer.send(record, (where, error) ->
                    say("%s  콜백: 오프셋 %d, 스레드 %s", ms(t0), where.offset(), thread()));
            say("%s  send 돌아옴: 끝났나요? %s, 브로커의 끝 번호 %d",
                    ms(t0), future.isDone(), end(topic, 0));
            var where = future.get();
            say("%s  get 돌아옴: 파티션 %d, 오프셋 %d",
                    ms(t0), where.partition(), where.offset());
            // #endregion
        }
    }
    static String ms(long t0) { return String.format("%3dms", Math.round((System.nanoTime() - t0) / 1e6 / 10.0) * 10); }
    static String thread() { return Thread.currentThread().getName().replaceAll(" \\|.*", ""); }
}

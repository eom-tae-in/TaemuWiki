package ch22;

import static lab.Lab.*;

import org.apache.kafka.clients.producer.ProducerRecord;

/** cli/22-markers가 들여다볼 파일을 만들어요. */
public class Marks {
    public static void main(String[] args) throws Exception {
        try (var tx = producer("transactional.id", "lab06-marks"); var plain = producer()) {
            tx.initTransactions();
            for (String how : new String[] {"commit", "abort"}) {
                long before = end("lab06-marks", 0);
                tx.beginTransaction(); tx.send(new ProducerRecord<>("lab06-marks", "A:R1", how)).get();
                if (how.equals("commit")) tx.commitTransaction(); else tx.abortTransaction();
                await(10, "표시", () -> end("lab06-marks", 0) == before + 2);
            }
            plain.send(new ProducerRecord<>("lab06-marks", "A:R2", "plain")).get();
        }
    }
}

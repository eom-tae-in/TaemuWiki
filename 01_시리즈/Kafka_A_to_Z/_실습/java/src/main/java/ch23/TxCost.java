package ch23;

import static lab.Lab.*;

import org.apache.kafka.clients.producer.*;

/** 2,000건을 보내며 트랜잭션 하나에 담는 건수를 바꿔요. */
public class TxCost {
    public static void main(String[] args) throws Exception {
        run(100); say("트랜잭션 없이 → %,dms", run(0));
        for (int size : new int[] {1000, 100, 10, 1}) say("%,5d건씩 묶음 → %,6dms, 확정 %,d번", size, run(size), 2000 / size);
    }
    static long run(int size) throws Exception {
        String topic = topic("tx-cost", 1);
        try (var p = size == 0 ? producer("linger.ms", 5) : producer("linger.ms", 5, "transactional.id", topic)) {
            if (size > 0) p.initTransactions(); else p.partitionsFor(topic);
            long t0 = System.nanoTime();
            for (int i = 0; i < 2000; i++) {
                if (size > 0 && i % size == 0) p.beginTransaction();
                p.send(new ProducerRecord<>(topic, "A:R" + i, "200점"));
                if (size > 0 && i % size == size - 1) p.commitTransaction();
            }
            p.flush(); return (System.nanoTime() - t0) / 1_000_000;
        }
    }
}

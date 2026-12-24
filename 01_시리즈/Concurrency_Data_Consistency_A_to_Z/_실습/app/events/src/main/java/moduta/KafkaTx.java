package moduta;

import static moduta.Db.*;

import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.*;

/** Kafka 트랜잭션을 취소해도 DB에 커밋한 것은 남아요. */
class KafkaTx {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("event.sql"); var topic = Topic.fresh("tx", 1); var x = new Rewards(db);
            try (var p = Topic.producer("transactional.id", "tx-" + topic.name)) {
                p.initTransactions();
                // #region tx
                p.beginTransaction();
                p.send(new ProducerRecord<>(topic.name, "R1", "보상 지급됨"));
                x.accept(new Reward("A", "E1", "R1", "RETURN", 200, 8));   // DB 커밋
                p.abortTransaction();                // Kafka만 취소돼요
                // #endregion
            }
            say("Kafka 트랜잭션을 취소한 뒤: 잔액 %,d", x.balance());
            say("  소비자가 커밋된 것만 읽으면 %d건, 기본값으로 읽으면 %d건", topic.all("isolation.level", "read_committed").size(), topic.all().size());
            must(x.balance() == 1200 && topic.all("isolation.level", "read_committed").isEmpty(), "DB는 그대로");
        });
    }
}

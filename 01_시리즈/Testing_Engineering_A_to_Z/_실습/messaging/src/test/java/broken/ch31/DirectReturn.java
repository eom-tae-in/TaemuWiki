package broken.ch31;

import bike.reward.*;
import message.*;
import org.apache.kafka.clients.producer.*;
import org.springframework.boot.SpringApplication;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 결함: 보낼 것을 적어 두지 않고, 저장한 다음 바로 보내요. */
public class DirectReturn {
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        try (var app = SpringApplication.run(MessageApp.class, args)) {
            var kafka = ((ProducerFactory<String, String>) app.getBean(ProducerFactory.class)).createProducer();
            giveBack(app.getBean(JdbcClient.class), new TransactionTemplate(app.getBean(PlatformTransactionManager.class)), app.getBean(RewardWriter.class), kafka, args[0], Crash.halt(args[1]));
        }
    }

    // #region wrong
    static void giveBack(JdbcClient jdbc, TransactionTemplate tx, RewardWriter writer,
                         Producer<String, String> kafka, String topic, Crash crash) throws Exception {
        tx.executeWithoutResult(s ->
                jdbc.sql("INSERT INTO ride_return VALUES ('A', 'R1', 'U1')").update());
        crash.at("보내기_전");               // 여기서 죽으면 보낼 것이 있었다는 사실도 사라져요
        var event = new RewardEvent("E1", 1, "A", "R1", "U1", "RETURN", 200);
        kafka.send(new ProducerRecord<>(topic, "U1", writer.write(event))).get();
    }
    // #endregion
}

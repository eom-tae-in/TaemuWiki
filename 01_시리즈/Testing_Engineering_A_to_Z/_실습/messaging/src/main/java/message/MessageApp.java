package message;

import bike.reward.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/** {@code relay 토픽 자리}나 {@code worker 토픽 그룹 순서 자리}로 띄우는 작은 프로그램. 자리에 오면 스스로 죽어요. */
@SpringBootApplication(scanBasePackages = {"message", "bike.reward"})
public class MessageApp {
    public static void main(String[] args) throws Exception {
        List<String> words = List.of(args).stream().filter(a -> !a.startsWith("--")).toList();
        try (var app = SpringApplication.run(MessageApp.class, args)) {
            if (words.get(0).equals("relay")) relay(app, words.get(1), words.get(2)); else worker(app, words);
        }
    }

    @SuppressWarnings("unchecked")
    private static void relay(org.springframework.context.ApplicationContext app, String topic, String place) throws Exception {
        var kafka = ((ProducerFactory<String, String>) app.getBean(ProducerFactory.class)).createProducer();
        int n = new Relay(app.getBean(JdbcClient.class), kafka, topic, Crash.halt(place)).publish();
        System.out.println("릴레이가 옮긴 것 " + n + "개");
    }

    @SuppressWarnings("unchecked")
    private static void worker(org.springframework.context.ApplicationContext app, List<String> w) {
        var tx = new TransactionTemplate(app.getBean(PlatformTransactionManager.class));
        try (var kafka = ((ConsumerFactory<String, String>) app.getBean(ConsumerFactory.class)).createConsumer(w.get(2), null)) {
            kafka.subscribe(List.of(w.get(1)));
            var worker = new RewardWorker(kafka, app.getBean(RewardReader.class), app.getBean(RewardDesk.class)::receive, tx, Crash.halt(w.get(4)), RewardWorker.Order.valueOf(w.get(3)));
            // 할 일이 없다고 하기 전에 자리를 배정받았는지부터 봐요
            for (int quiet = 0; quiet < 5; ) quiet = worker.pollOnce() == 0 && !kafka.assignment().isEmpty() ? quiet + 1 : 0;
            System.out.println("더 읽을 것이 없음");
        }
    }
}

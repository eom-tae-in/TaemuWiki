package moduta;

import static moduta.Db.*;

import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

/** 같은 규칙을 Spring Kafka로. 충돌은 세 번 해 보지 않고 바로 격리 토픽으로 보내요. */
@Configuration @ImportAutoConfiguration(KafkaAutoConfiguration.class)
class SpringListener {
    static Rewards rewards; static final BlockingQueue<String> said = new LinkedBlockingQueue<>(); static int failFirst;

    // #region listener
    @KafkaListener(topics = "${moduta.topic}", groupId = "${moduta.topic}-rewards")
    void on(String body) {
        var result = rewards.accept(Reward.of(body));    // DB 커밋까지 끝나요
        said.add(result.name());                                            // 기록
        if (result == Rewards.Result.CONFLICT)
            throw new BadEvent(body);                    // 다시 해도 똑같아요
    }                                                    // 돌아가면 위치가 적혀요

    @Bean DefaultErrorHandler errors(KafkaTemplate<Object, Object> kafka) {
        var toDlt = new DeadLetterPublishingRecoverer(kafka);
        var handler = new DefaultErrorHandler(toDlt, new FixedBackOff(200, 2));
        handler.addNotRetryableExceptions(BadEvent.class);
        return handler;
    }
    // #endregion

    static class BadEvent extends RuntimeException { BadEvent(String body) { super(body); } }

    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("event.sql"); rewards = new Rewards(db); said.clear(); var topic = Topic.fresh("spring", 1); var dlt = new Topic(topic.name + "-dlt");
            try (var admin = org.apache.kafka.clients.admin.Admin.create(Map.of("bootstrap.servers", Topic.AT))) { admin.createTopics(List.of(new org.apache.kafka.clients.admin.NewTopic(dlt.name, 1, (short) 1))).all().get(); }
            var app = new SpringApplication(SpringListener.class); app.setWebApplicationType(WebApplicationType.NONE); app.setBannerMode(Banner.Mode.OFF); app.setLogStartupInfo(false);
            app.setDefaultProperties(Map.of("spring.kafka.bootstrap-servers", Topic.AT, "spring.kafka.consumer.auto-offset-reset", "earliest", "moduta.topic", topic.name, "logging.level.root", "off"));
            try (var c = app.run()) {
                var e1 = new Reward("A", "E1", "R1", "RETURN", 200, 8);
                for (var e : List.of(e1, e1, new Reward("A", "E1", "R1", "RETURN", 900, 8), new Reward("A", "E2", "R1", "RETURN", 200, 8))) topic.send("R1", e.body());
                var four = new ArrayList<String>(); for (int i = 0; i < 4; i++) four.add(said.poll(20, TimeUnit.SECONDS));
                Thread.sleep(500);
                say("판정 %s, 더 온 것 %d번, 잔액 %,d, 격리 토픽 %d건", four, said.size(), rewards.balance(), dlt.count());
                must(four.equals(List.of("APPLIED", "REPLAY", "CONFLICT", "SAME_GRANT")) && dlt.count() == 1 && said.isEmpty(), "예상과 달라요");
            }
        });
    }
}

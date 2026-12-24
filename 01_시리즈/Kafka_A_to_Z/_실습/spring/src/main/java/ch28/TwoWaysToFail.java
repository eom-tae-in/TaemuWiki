package ch28;

import static lab.Lab.*;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.core.KafkaTemplate;

/** send()가 바로 예외를 던지는 실패와, 나중에 결과로만 알려 주는 실패를 나눠 봐요. */
public class TwoWaysToFail {
    @EnableAutoConfiguration
    static class App {
        final KafkaTemplate<String, String> template;
        App(KafkaTemplate<String, String> template) { this.template = template; }
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("fail", 1, "max.message.bytes=1000");      // 브로커는 1,000바이트까지만 받아요
        try (var app = new SpringApplicationBuilder(App.class).run()) {
            var template = app.getBean(App.class).template;
            // #region now
            say("[1.5MB: 프로듀서가 보내기 전에 거절]");
            try {
                template.send(topic, "A:R1", "x".repeat(1_500_000));
                say("send() 다음 줄로 넘어왔어요");
            } catch (Exception e) {
                say("send()가 던짐: %s, 원인 %s",
                        e.getClass().getSimpleName(), e.getCause().getClass().getSimpleName());
            }
            // #endregion
            // #region later
            say("%n[2KB: 브로커가 받은 뒤 거절]");
            var future = template.send(topic, "A:R1", "x".repeat(2_000));
            say("send() 다음 줄로 넘어왔어요");
            template.flush();                       // 결과가 정해질 때까지 기다려요
            say("결과: 실패=%s", future.isCompletedExceptionally());
            // #endregion
            say("토픽에 있는 것 %d건", end(topic, 0));
        }
    }
}

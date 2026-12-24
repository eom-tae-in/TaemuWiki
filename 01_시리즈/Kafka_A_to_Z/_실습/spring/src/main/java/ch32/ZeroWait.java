package ch32;

import static lab.Lab.*;

import java.util.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.listener.DefaultErrorHandler;

/** 쉬는 시간이 0인데 왜 열 번에 몇 초가 걸릴까요? 되감은 뒤 다시 가져오는(fetch) 시간을 재요. */
public class ZeroWait {
    static class KeepRecords extends PoisonPill.App {
        // #region keep
        @Bean DefaultErrorHandler errorHandler() {
            var handler = new DefaultErrorHandler();   // 기본값: 쉬지 않고 아홉 번 더
            handler.setSeekAfterError(false);          // 되감지 않고 받아 둔 것을 다시 줘요
            return handler;
        }
        // #endregion
    }

    public static void main(String[] args) throws Exception {
        time("기본값", PoisonPill.App.class);
        time("fetch.max.wait.ms=50", PoisonPill.App.class, "--spring.kafka.consumer.fetch-max-wait=50ms");
        time("seekAfterError=false", KeepRecords.class);
    }

    static void time(String what, Class<?> config, String... more) throws Exception {
        String topic = topic("zero", 1), group = group("zero"); PoisonPill.calls.clear(); PoisonPill.done.clear();
        var all = new ArrayList<>(List.of("--topic=" + topic, "--group=" + group)); all.addAll(List.of(more));
        try (var app = new SpringApplicationBuilder(config).properties("logging.level.root=off").run(all.toArray(String[]::new)); var p = producer()) {
            await(20, "맡음", () -> Objects.equals(PoisonPill.assigned(group), 1));
            PoisonPill.start = System.nanoTime();
            for (String v : List.of("R1", "R2", "R3")) send(p, topic, 0, "A:" + v, v);
            await(20, "R3", () -> PoisonPill.done.containsKey("R3"));
            say("%s R2를 %d번 부르고 R3까지 %.1f초", wide(what, 22), PoisonPill.calls.get("R2").size(), PoisonPill.done.get("R3") / 1000.0);
        }
    }
}

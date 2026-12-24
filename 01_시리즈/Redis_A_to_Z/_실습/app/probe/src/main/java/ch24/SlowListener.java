package ch24;

import lab.*;

import static lab.Lab.*;

/** 받기만 하고 읽지 않는 구독자가 있어요. 서버는 얼마나 쌓아 두다가 끊나요? */
public class SlowListener {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis("--client-output-buffer-limit", "pubsub 1mb 512kb 60")) {
            var redis = lab.cmd();
            try (var lazy = new Raw(lab.port)) {
                lazy.put("SUBSCRIBE", "lab05:tenant:A"); lazy.flush();       // 이 뒤로는 읽지 않아요
                pause(200);
                String big = "x".repeat(10_000); int sent = 0; long got = 1;
                while (got > 0 && sent < 5000) { got = redis.publish("lab05:tenant:A", big); sent++; }
                say("1만 글자짜리를 %,d번 보냈을 때 받는 연결이 0개가 됐어요", sent);
                say("그전까지 PUBLISH의 답은 줄곧 1이었어요. 읽었다는 뜻이 아니에요");
                say("서버가 끊은 까닭: %s", lab.cli("INFO", "stats").lines().filter(l -> l.startsWith("client_output_buffer_limit_disconnections")).findFirst().orElse("?").strip());
            }
        }
    }
}

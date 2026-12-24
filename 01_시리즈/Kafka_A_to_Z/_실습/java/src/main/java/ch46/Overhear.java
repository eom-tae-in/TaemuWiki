package ch46;

import static lab.Lab.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import lab.Secure;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;

/** 앱과 브로커 사이의 선에 끼어들어 지나가는 바이트를 모두 베껴요. 암호화가 없으면 손님 번호가 그대로 보여요. */
public class Overhear {
    static final ByteArrayOutputStream heard = new ByteArrayOutputStream();

    // #region tap
    static void copy(InputStream in, OutputStream out) {
        new Thread(() -> {
            try (in; out) {
                var buffer = new byte[8192];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    synchronized (heard) { heard.write(buffer, 0, n); }   // 베끼고
                    out.write(buffer, 0, n);                              // 그대로 넘겨요
                }
            } catch (IOException closed) { }
        }).start();
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        boolean locked = Files.exists(Path.of(Secure.KEYS)); String topic, pw = Secure.password(); var via = System.getenv("PROXY_BS").split(":"); var real = System.getenv("PROXY_IN").split(":");
        var door = new ServerSocket(Integer.parseInt(via[1]), 10, InetAddress.getByName(via[0]));
        var guard = new Thread(() -> { try { while (true) { var a = door.accept(); var b = new Socket(real[0], Integer.parseInt(real[1])); copy(a.getInputStream(), b.getOutputStream()); copy(b.getInputStream(), a.getOutputStream()); } } catch (IOException closed) { } });
        guard.setDaemon(true); guard.start();
        Properties p;
        if (locked) try (var boss = Secure.boss()) {
            topic = Secure.topic(boss, "tap", 1); Secure.user(boss, "returns", pw); p = config(Secure.as("returns", pw));
            Secure.allow(boss, Secure.rule("returns", org.apache.kafka.common.resource.ResourceType.TOPIC, topic, org.apache.kafka.common.resource.PatternType.LITERAL, org.apache.kafka.common.acl.AclOperation.WRITE));
        } else { topic = topic("tap", 1); p = config(); }
        p.put("bootstrap.servers", System.getenv("PROXY_BS"));
        try (var out = new KafkaProducer<>(p, new StringSerializer(), new StringSerializer())) {
            out.send(new ProducerRecord<>(topic, "seoul:R1", "{\"userId\":\"U1\",\"phone\":\"010-0000-1234\",\"points\":200}")).get();
        }
        String text = new String(heard.toByteArray(), StandardCharsets.ISO_8859_1);
        say("[%s]", locked ? "SASL_SSL: 암호화한 문" : "PLAINTEXT: 암호화하지 않은 문");
        for (String word : List.of("seoul:R1", "010-0000-1234", "\"points\":200", topic)) say("  %s%s", wide(word.equals(topic) ? "토픽 이름" : word, 20), text.contains(word) ? "보여요" : "안 보여요");
        door.close(); System.exit(0);
    }
}

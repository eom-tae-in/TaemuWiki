package ch46;

import static lab.Lab.*;
import static lab.Secure.rule;
import static org.apache.kafka.common.acl.AclOperation.*;
import static org.apache.kafka.common.resource.PatternType.*;
import static org.apache.kafka.common.resource.ResourceType.*;

import java.time.Duration;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import lab.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 부산(B) 담당 앱이 서울(A)의 반납을 읽지 못하게 하고 싶어요. 토픽 하나를 나눠 쓰면 레코드의 키로는 막을 수 없어요. */
public class SameTopic {
    static final java.security.SecureRandom dice = new java.security.SecureRandom();

    // #region cipher
    static byte[] gcm(int mode, SecretKey key, byte[] iv, byte[] in) throws Exception {
        var c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, key, new GCMParameterSpec(128, iv));
        return c.doFinal(in);
    }
    /** 지역마다 다른 열쇠로 값만 잠가요. */
    static String lock(SecretKey key, String value) throws Exception {
        var iv = new byte[12]; dice.nextBytes(iv);          // 값마다 새로 뽑아요
        var sealed = gcm(Cipher.ENCRYPT_MODE, key, iv, value.getBytes());
        var text = Base64.getEncoder();
        return text.encodeToString(iv) + "." + text.encodeToString(sealed);
    }
    static String open(SecretKey key, String locked) throws Exception {
        var part = locked.split("\\."); var bytes = Base64.getDecoder();
        return new String(gcm(Cipher.DECRYPT_MODE, key, bytes.decode(part[0]), bytes.decode(part[1])));
    }
    // #endregion

    static void show(String way, List<org.apache.kafka.clients.consumer.ConsumerRecord<String, String>> got, SecretKey mine) {
        long of = got.stream().filter(r -> r.key().startsWith("A:")).count();
        long read = got.stream().filter(r -> r.key().startsWith("A:")).filter(r -> { if (mine == null) return true; try { open(mine, r.value()); return true; } catch (Exception cannot) { return false; } }).count();
        say("%s%s%s%d건", wide(way, 32), wide("부산 %d건, 서울 %d건".formatted(got.size() - of, of), 24), wide(of == 0 ? "모름" : "키, 시각, 건수", 18), read);
    }
    static List<org.apache.kafka.clients.consumer.ConsumerRecord<String, String>> read(String pw, List<String> topics) {
        try (var c = consumer("busan", Secure.as("busan", pw))) {
            c.subscribe(topics); var got = new ArrayList<org.apache.kafka.clients.consumer.ConsumerRecord<String, String>>();
            for (long end = System.nanoTime() + 4_000_000_000L; System.nanoTime() < end; ) try { c.poll(Duration.ofMillis(200)).forEach(got::add); } catch (org.apache.kafka.common.errors.TopicAuthorizationException no) { say("  (읽기 거절: %s)", no.unauthorizedTopics().stream().map(t -> t.contains("-A-") ? "서울 토픽" : t).toList()); break; }
            return got;
        }
    }

    public static void main(String[] args) throws Exception {
        String pw = Secure.password();
        try (var boss = Secure.boss()) {
            Secure.user(boss, "busan", pw); Secure.allow(boss, rule("busan", GROUP, "busan", LITERAL, READ));
            var a = KeyGenerator.getInstance("AES").generateKey(); var b = KeyGenerator.getInstance("AES").generateKey();
            String one = Secure.topic(boss, "all", 1), sealed = Secure.topic(boss, "sealed", 1), forA = Secure.topic(boss, "returns-A", 1), forB = Secure.topic(boss, "returns-B", 1);
            var p0 = new Properties(); try (var in = java.nio.file.Files.newInputStream(java.nio.file.Path.of(System.getenv("RUN"), "admin.properties"))) { p0.load(in); } var flat = new ArrayList<Object>(); p0.forEach((k, v) -> { flat.add(k); flat.add(v); });
            try (var p = producer(flat.toArray())) {
                for (int i = 1; i <= 6; i++) {
                    boolean seoul = i % 2 == 1; String key = (seoul ? "A:R" : "B:R") + i, v = "E" + i + ",200,010-0000-000" + i;
                    p.send(new ProducerRecord<>(one, key, v)); p.send(new ProducerRecord<>(sealed, key, lock(seoul ? a : b, v))); p.send(new ProducerRecord<>(seoul ? forA : forB, key, v));
                }
            }
            say("%s%s%s%s", wide("서울 3건, 부산 3건을 담는 방법", 32), wide("부산 앱이 받은 것", 24), wide("서울에 대해 안 것", 18), "읽은 서울의 내용");
            Secure.allow(boss, rule("busan", TOPIC, one, LITERAL, READ)); show("토픽 하나에 함께", read(pw, List.of(one)), null);
            Secure.allow(boss, rule("busan", TOPIC, sealed, LITERAL, READ)); show("함께 담고 지역마다 암호화", read(pw, List.of(sealed)), b);
            Secure.allow(boss, rule("busan", TOPIC, forB, LITERAL, READ)); show("지역마다 다른 토픽", read(pw, List.of(forB)), null);
            say("%n지역마다 다른 토픽일 때, 부산 앱이 서울 토픽을 달라고 하면"); read(pw, List.of(forA));
        }
    }
}

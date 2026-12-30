package lab;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** 서버가 여러 대인 채팅. 서버 사이의 길을 고를 수 있어요: --relay=none|redis|kafka, --group=카프카 소비자 그룹, --kafka=카프카의 주소 */
@SpringBootApplication @EnableWebSocket @RestController
public class App extends TextWebSocketHandler implements WebSocketConfigurer, CommandLineRunner {
    @Value("${name:A}") String name;
    @Value("${relay:none}") String relay;
    @Value("${group:}") String group;
    @Value("${kafka:localhost:9092}") String broker;
    final Map<String, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();       // 이 서버에 붙은 손님만
    final AtomicLong heard = new AtomicLong();                                        // 서버 사이의 길에서 받은 글
    final StringRedisTemplate redis; final RedisMessageListenerContainer ears = new RedisMessageListenerContainer();
    final MessageListener ear = (m, p) -> { heard.incrementAndGet(); tell(new String(m.getChannel()).substring(5), new String(m.getBody())); };
    KafkaProducer<String, String> kafka;

    App(StringRedisTemplate redis, RedisConnectionFactory line) { this.redis = redis; ears.setConnectionFactory(line); ears.setRecoveryInterval(500); ears.afterPropertiesSet(); }
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry r) { r.addHandler(this, "/chat").setAllowedOrigins("*"); }   // 실습용

    static String room(WebSocketSession s) { return UriComponentsBuilder.fromUri(s.getUri()).build().getQueryParams().getFirst("room"); }

    @Override public void afterConnectionEstablished(WebSocketSession me) throws Exception {
        String id = room(me);
        rooms.compute(id, (k, guests) -> {
            if (guests == null) { guests = ConcurrentHashMap.newKeySet(); if (relay.equals("redis")) ears.addMessageListener(ear, new ChannelTopic("room:" + id)); }
            guests.add(me); return guests;                                            // 그 방의 첫 손님이 오면 그 방만 구독해요
        });
        me.sendMessage(new TextMessage("서버 " + name));
    }
    @Override public void afterConnectionClosed(WebSocketSession me, CloseStatus status) {
        String id = room(me);
        rooms.computeIfPresent(id, (k, guests) -> {
            guests.remove(me); if (!guests.isEmpty()) return guests;
            if (relay.equals("redis")) ears.removeMessageListener(ear, new ChannelTopic("room:" + id));
            return null;                                                              // 마지막 손님이 나가면 구독을 끊어요
        });
    }
    @Override protected void handleTextMessage(WebSocketSession me, TextMessage message) {
        String id = room(me), text = message.getPayload();
        switch (relay) {
            case "redis" -> { try { redis.convertAndSend("room:" + id, text); } catch (RuntimeException down) { } }   // 신호를 못 보내도 손님의 연결은 지켜요
            case "kafka" -> kafka.send(new ProducerRecord<>("chat", id, text));       // 방 번호가 열쇠라 같은 방은 순서대로
            default -> tell(id, text);
        }
    }
    /** 이 서버에 붙은 그 방의 손님에게 전해요 */
    void tell(String id, String text) {
        for (var guest : rooms.getOrDefault(id, Set.of())) try { synchronized (guest) { guest.sendMessage(new TextMessage(text)); } } catch (Exception gone) { }
    }

    @Override public void run(String... args) {
        if (relay.equals("redis")) ears.start();
        if (!relay.equals("kafka")) return;
        kafka = new KafkaProducer<>(Map.of("bootstrap.servers", broker, "linger.ms", "0"), new StringSerializer(), new StringSerializer());
        Thread.ofPlatform().daemon().start(() -> {
            String who = group.isEmpty() ? "chat-" + name : group;                    // 서버마다 다른 그룹이어야 모두가 모든 글을 받아요
            try (var ear = new KafkaConsumer<>(Map.of("bootstrap.servers", broker, "group.id", who, "auto.offset.reset", "latest"), new StringDeserializer(), new StringDeserializer())) {
                ear.subscribe(List.of("chat"));
                while (true) for (var r : ear.poll(Duration.ofMillis(200))) { heard.incrementAndGet(); tell(r.key(), r.value()); }
            }
        });
    }
    @GetMapping("/hello") String hello() { return "안녕\n"; }
    @GetMapping("/state") String state() { return name + " 손님 " + rooms.values().stream().mapToInt(Set::size).sum() + "명, 서버 사이에서 받은 글 " + heard.get() + "개\n"; }
    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

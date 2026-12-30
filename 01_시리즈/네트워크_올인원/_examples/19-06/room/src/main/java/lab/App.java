package lab;

import java.security.Principal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/** 방 번호로 나뉜 채팅. 방마다 받을 사람을 고르는 일을 STOMP 브로커가 해요. */
@SpringBootApplication
@Controller
public class App {
    final SimpMessagingTemplate post;
    App(SimpMessagingTemplate post) { this.post = post; }

    record Said(String who, String text) {}

    @MessageMapping("/rooms/{id}")                                    // /app/rooms/7 로 온 말
    void said(@DestinationVariable String id, String text, Principal who) {
        post.convertAndSend("/topic/rooms/" + id, new Said(who == null ? "손님" : who.getName(), text));
    }

    /** 번호를 붙인 글을 한꺼번에 보내요. 순서가 지켜지는지 보려고 써요. */
    @GetMapping("/burst") @ResponseBody String burst(@RequestParam int n) {
        for (int i = 1; i <= n; i++) post.convertAndSend("/topic/count", i);
        return n + "개 보냄\n";
    }
    @GetMapping("/hello") @ResponseBody String hello() { return "안녕\n"; }
    @GetMapping(path = "/", produces = "text/html") @ResponseBody String page() { return "<!doctype html><title>방</title>"; }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

@Configuration
@EnableWebSocketMessageBroker
class Wire implements WebSocketMessageBrokerConfigurer {
    @Value("${order:false}") boolean order;       // 나가는 글의 순서
    @Value("${inorder:false}") boolean inorder;   // 들어오는 글의 순서

    @Override public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.setPreserveReceiveOrder(inorder);
        registry.addEndpoint("/ws");
        registry.addEndpoint("/sock").withSockJS();
    }
    @Override public void configureMessageBroker(MessageBrokerRegistry registry) {
        var clock = new ThreadPoolTaskScheduler(); clock.setThreadNamePrefix("beat-"); clock.initialize();
        registry.setApplicationDestinationPrefixes("/app");
        registry.enableSimpleBroker("/topic", "/queue").setHeartbeatValue(new long[] {10_000, 10_000}).setTaskScheduler(clock);
        registry.setPreservePublishOrder(order);
    }
    /** 들어오는 프레임을 하나씩 살펴요. 토큰은 CONNECT에서, 방에 들어갈 자격은 SUBSCRIBE에서 봐요. */
    @Override public void configureClientInboundChannel(ChannelRegistration in) {
        in.interceptors(new ChannelInterceptor() {
            @Override public Message<?> preSend(Message<?> message, MessageChannel channel) {
                var head = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (head == null) return message;
                if (head.getCommand() == StompCommand.CONNECT) {
                    String token = head.getFirstNativeHeader("Authorization");
                    if ("Bearer mina-token".equals(token)) head.setUser(() -> "mina");
                    else if (token != null) throw new IllegalArgumentException("모르는 토큰");
                }
                if (head.getCommand() == StompCommand.SUBSCRIBE && "/topic/rooms/boss".equals(head.getDestination())
                        && (head.getUser() == null || !head.getUser().getName().equals("boss")))
                    throw new IllegalArgumentException("들어갈 수 없는 방");
                return message;
            }
        });
    }
}

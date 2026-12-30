package lab;

import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.handler.SimpleUrlHandlerMapping;
import org.springframework.web.reactive.socket.WebSocketHandler;
import reactor.core.publisher.*;

/** 같은 일을 하는 서버(WebFlux, Reactor Netty) */
@SpringBootApplication @RestController
public class App {
    final AtomicInteger guests = new AtomicInteger(); final Sinks.Many<String> mouth = Sinks.many().multicast().directBestEffort();
    @Bean HandlerMapping live() {
        WebSocketHandler h = s -> { guests.incrementAndGet(); return s.send(mouth.asFlux().map(s::textMessage)).and(s.receive()).doFinally(e -> guests.decrementAndGet()); };
        return new SimpleUrlHandlerMapping(Map.of("/live", h), -1);
    }
    @GetMapping("/hello") String hello() { return "안녕\n"; }
    @GetMapping("/heap") String heap() { System.gc(); return guests.get() + " " + ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }
    @GetMapping("/shout") String shout() { long t = System.nanoTime(); mouth.tryEmitNext("x".repeat(200)); return "" + (System.nanoTime() - t) / 1_000_000; }
    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

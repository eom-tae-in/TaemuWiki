package lab;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 주문 소식을 SSE로 흘려보내는 앱. */
@SpringBootApplication
@EnableScheduling
@RestController
public class App {
    final List<String> all = new ArrayList<>();                      // 지금까지의 소식. 번호는 1부터
    final List<SseEmitter> guests = new CopyOnWriteArrayList<>();    // 붙어 있는 손님들

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    synchronized SseEmitter stream(@RequestHeader(name = "Last-Event-ID", defaultValue = "0") int header,
                                   @RequestParam(name = "last", defaultValue = "0") int query) throws IOException {
        int last = Math.max(header, query);                          // 새로 만든 EventSource는 헤더를 못 보내서 주소로도 받아요
        var guest = new SseEmitter(0L);                              // 0은 한도 없음
        guest.onCompletion(() -> guests.remove(guest));
        guest.send(SseEmitter.event().comment("hi").reconnectTime(1000));
        for (int no = last + 1; no <= all.size(); no++) send(guest, no);   // 끊긴 사이의 소식부터
        guests.add(guest);
        System.out.println("손님이 붙음, Last-Event-ID=" + last);
        return guest;
    }

    void send(SseEmitter guest, int no) {
        try {
            guest.send(SseEmitter.event().id("" + no).name("order").data(all.get(no - 1)));
        } catch (IOException e) {
            System.out.println("손님이 떠난 것을 앎: " + e.getMessage());
        }
    }

    @PostMapping("/news")
    synchronized String add(@RequestParam String text) {
        all.add(text);
        for (var guest : guests) send(guest, all.size());
        return "소식 " + all.size() + "번을 " + guests.size() + "명에게\n";
    }

    /** 심장 박동: 소식이 없어도 주석 한 줄을 보내요. 떠난 손님을 알아채고, 중간의 장비가 끊지 않게 해요. */
    @Scheduled(fixedRateString = "${beat:15000}")
    synchronized void beat() {
        for (var guest : guests) {
            try { guest.send(SseEmitter.event().comment("beat")); }
            catch (IOException e) { System.out.println("손님이 떠난 것을 앎: " + e.getMessage()); }
        }
    }

    /** 한도를 안 정한 SseEmitter. Tomcat의 비동기 한도(30초)를 따라요. */
    @GetMapping(path = "/default", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter unset() throws IOException { var guest = new SseEmitter(); guest.send(SseEmitter.event().comment("hi")); return guest; }

    /** 모두 끊기. 배포로 서버가 바뀐 것을 흉내 내요. */
    @PostMapping("/cut")
    synchronized String cut() { guests.forEach(SseEmitter::complete); return "모두 끊음\n"; }

    @GetMapping("/guests") String guests() { return guests.size() + "명\n"; }
    @GetMapping("/hello") String hello() { return "안녕\n"; }
    @GetMapping(path = "/", produces = "text/html") String page() { return "<!doctype html><title>소식</title>"; }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

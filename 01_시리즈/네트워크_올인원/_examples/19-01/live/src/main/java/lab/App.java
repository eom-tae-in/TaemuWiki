package lab;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.DeferredResult;

/** 주문 하나의 상태를 세 가지 방법으로 알려 주는 앱. 번호(no)는 상태가 바뀔 때마다 하나씩 커져요. */
@SpringBootApplication
@RestController
public class App {
    record News(int no, String text, long at) {}
    record Waiter(int after, DeferredResult<ResponseEntity<News>> reply) {}

    static final ResponseEntity<News> NOTHING = ResponseEntity.noContent().build();   // 204, 새 소식 없음
    final List<News> all = new ArrayList<>();          // 지금까지의 소식. 번호는 1부터
    final List<Waiter> waiting = new ArrayList<>();    // 답을 미뤄 둔 손님들

    /** Short Polling: 있으면 주고 없으면 곧바로 204. */
    @GetMapping("/news")
    synchronized ResponseEntity<News> now(@RequestParam int after) {
        return all.size() > after ? ResponseEntity.ok(all.get(after)) : NOTHING;
    }

    /** Long Polling: 없으면 답을 미뤄 둬요. 스레드는 돌려주고, 25초가 지나면 204로 끝내요. */
    @GetMapping("/news/wait")
    synchronized DeferredResult<ResponseEntity<News>> later(@RequestParam int after,
                                                            @RequestParam(defaultValue = "25000") long ms) {
        var reply = new DeferredResult<ResponseEntity<News>>(ms, NOTHING);
        if (all.size() > after) { reply.setResult(ResponseEntity.ok(all.get(after))); return reply; }
        var me = new Waiter(after, reply);
        waiting.add(me);
        reply.onCompletion(() -> { synchronized (this) { waiting.remove(me); } });
        return reply;
    }

    /** 잘못 만든 Long Polling 하나: 스레드를 붙잡고 기다려요. */
    @GetMapping("/news/hold")
    synchronized ResponseEntity<News> hold(@RequestParam int after) throws InterruptedException {
        long end = System.currentTimeMillis() + 25_000, left;
        while (all.size() <= after && (left = end - System.currentTimeMillis()) > 0) wait(left);
        return now(after);
    }

    /** 잘못 만든 Long Polling 둘: 번호를 안 받고 "다음 소식"만 줘요. */
    @GetMapping("/news/next")
    DeferredResult<ResponseEntity<News>> next() {
        synchronized (this) { return later(all.size(), 25_000); }
    }

    @PostMapping("/news")
    synchronized String add(@RequestParam String text) {
        var news = new News(all.size() + 1, text, System.currentTimeMillis());
        all.add(news);
        notifyAll();
        for (var w : List.copyOf(waiting)) if (all.size() > w.after) w.reply.setResult(ResponseEntity.ok(all.get(w.after)));
        return "소식 " + news.no + "번\n";
    }

    @GetMapping("/hello") String hello() { return "안녕\n"; }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

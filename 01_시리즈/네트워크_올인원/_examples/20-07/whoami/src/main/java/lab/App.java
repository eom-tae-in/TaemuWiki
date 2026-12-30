package lab;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;

/** 손님의 주소를 세 가지 방법으로 말해 주는 앱 */
@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @GetMapping("/who") String who(HttpServletRequest q) {
        return "getRemoteAddr %s  isSecure %s\n".formatted(q.getRemoteAddr(), q.isSecure());
    }

    /** 사장만 들어오는 곳. 172.28.78.99만 들어오게 하고 싶어요 */
    @GetMapping("/wrong") String wrong(@RequestHeader("X-Forwarded-For") String list) {
        return gate(list.split(",")[0].trim());                     // 틀린 방법: 손님이 적은 첫 값을 믿어요
    }
    @GetMapping("/right") String right(HttpServletRequest q) { return gate(q.getRemoteAddr()); }

    static String gate(String who) { return (who.equals("172.28.78.99") ? "들어오세요 " : "돌아가세요 ") + who + "\n"; }
}

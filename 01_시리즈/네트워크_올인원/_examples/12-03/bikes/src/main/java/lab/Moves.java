package lab;

import java.net.URI;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

/** 12-08에서 써요. 다른 곳으로 보내는 여러 방법이에요. */
@Controller
class Moves {
    private final AtomicInteger paid = new AtomicInteger();

    /** 부른 메서드가 무엇이든 정한 코드로 to에 보내요 */
    @RequestMapping("/go/{code}")
    ResponseEntity<Void> go(@PathVariable int code, @RequestParam(defaultValue = "/landed") String to) {
        return ResponseEntity.status(code).location(URI.create(to)).build();
    }

    /** 도착한 요청의 모습 */
    @RequestMapping(path = "/landed", produces = "text/plain;charset=UTF-8")
    @ResponseBody
    String landed(HttpServletRequest q, @RequestBody(required = false) String body) {
        String token = q.getHeader("Authorization");
        return q.getMethod() + " 본문 " + (body == null ? "없음" : body) + ", Authorization " + (token == null ? "없음" : "있음")
                + ", 주소 " + q.getRequestURI() + "\n";
    }

    /** 서버 안에서 넘겨요. 손님은 옮긴 것을 몰라요 */
    @RequestMapping("/inside")
    String inside() { return "forward:/landed"; }

    /** 결제를 받고 바로 화면을 줘요. 새로 고치면 다시 결제돼요 */
    @PostMapping(path = "/pay-page", produces = "text/html;charset=UTF-8")
    @ResponseBody
    String payPage() { return "<h1>결제 " + paid.incrementAndGet() + "번째</h1>"; }

    /** 결제를 받고 결과 주소로 보내요. 새로 고치면 결과만 다시 봐요 */
    @PostMapping("/pay-303")
    ResponseEntity<Void> pay303() {
        return ResponseEntity.status(303).location(URI.create("/receipt?n=" + paid.incrementAndGet())).build();
    }

    @GetMapping(path = "/receipt", produces = "text/html;charset=UTF-8")
    @ResponseBody
    String receipt(@RequestParam int n) { return "<h1>영수증 " + n + ", 지금까지 결제 " + paid.get() + "번</h1>"; }

    /** 로그인 뒤 돌아갈 곳. 우리 사이트 안의 주소만 받아요 */
    @GetMapping("/back")
    ResponseEntity<Void> back(@RequestParam String to) {
        return ResponseEntity.status(302).location(URI.create(safe(to) ? to : "/")).build();
    }

    static boolean safe(String to) {
        if (!to.startsWith("/") || to.startsWith("//") || to.indexOf('\\') >= 0) return false;
        try { URI u = new URI(to); return u.getHost() == null && u.getScheme() == null; }
        catch (java.net.URISyntaxException e) { return false; }
    }
}

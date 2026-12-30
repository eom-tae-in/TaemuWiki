package lab;

import java.net.URI;
import java.util.Collections;
import java.util.TreeMap;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** 12-05에서 써요. 앱에 닿은 헤더를 그대로 보여 주고, 앱이 만드는 주소를 보여 줘요. */
@RestController
class Headers {

    /** 앱이 받은 헤더를 한 줄에 하나씩 */
    @RequestMapping(path = "/seen", produces = "text/plain;charset=UTF-8")
    String seen(HttpServletRequest q) {
        var all = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        for (String n : Collections.list(q.getHeaderNames()))
            all.put(n, String.join(", ", Collections.list(q.getHeaders(n))));
        var out = new StringBuilder(q.getMethod() + "\n");
        all.forEach((k, v) -> out.append(k).append(": ").append(v).append('\n'));
        return out.toString();
    }

    /** 앱이 생각하는 손님의 주소와, 우리 주소 */
    @GetMapping(path = "/where", produces = "text/plain;charset=UTF-8")
    String where(HttpServletRequest q) {
        return "손님 " + q.getRemoteAddr() + ", 우리 " + q.getRequestURL() + "\n";
    }

    /** 새로 만들고 그 주소를 Location으로 알려 줘요. 주소는 지금 온 요청에서 만들어요 */
    @PostMapping("/stations")
    ResponseEntity<Void> station() {
        URI made = ServletUriComponentsBuilder.fromCurrentRequest().path("/1").build().toUri();
        return ResponseEntity.created(made).build();
    }
}

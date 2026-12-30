package lab;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** 12-07에서 써요. 큰 목록과, 1초에 한 줄씩 만드는 답이에요. */
@RestController
class Streams {
    record Place(int id, String name, int bikes, double lat, double lon) {}
    static final String[] AREA = {"강남구", "마포구", "종로구", "송파구", "성북구"};

    /** 늘 같은 내용이 나오는 대여소 목록 */
    @GetMapping("/places")
    List<Place> places(@RequestParam(defaultValue = "2000") int n) {
        return IntStream.rangeClosed(1, n).mapToObj(i -> new Place(i, AREA[i % 5] + " 대여소 " + i,
                i * 7 % 30, 37.4 + i * 37 % 2000 / 10000.0, 126.8 + i * 91 % 3000 / 10000.0)).toList();
    }

    /**
     * 0초, 1초, 2초에 한 줄씩 보내요. 전체 길이를 미리 알 수 없어요.
     * out.flush()는 Spring Framework 7.0.6부터 기본으로 아무 일도 하지 않아서, held=true면 끝날 때 한꺼번에 나가요.
     */
    @GetMapping("/lines")
    ResponseEntity<StreamingResponseBody> lines(@RequestParam(defaultValue = "false") boolean held, HttpServletResponse res) {
        StreamingResponseBody body = out -> {
            for (int i = 1; i <= 3; i++) {
                if (i > 1) try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
                out.write((i + "번째 줄\n").getBytes(StandardCharsets.UTF_8));
                if (held) out.flush(); else res.flushBuffer();
            }
        };
        return ResponseEntity.ok().contentType(new MediaType("text", "plain", StandardCharsets.UTF_8)).body(body);
    }
}

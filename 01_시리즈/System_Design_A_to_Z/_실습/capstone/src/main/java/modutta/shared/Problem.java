package modutta.shared;

import java.net.URI;
import org.springframework.http.*;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.*;

/** 업무 규칙 때문에 못 한 일. 코드가 이용자에게 보일 문장과 다음 행동을 함께 정해요. */
public class Problem extends RuntimeException {
    final HttpStatus status; final String code, title, next;
    public Problem(HttpStatus status, String code, String title, String next) {
        super(code); this.status = status; this.code = code; this.title = title; this.next = next;
    }

    @RestControllerAdvice
    static class Handler {
        // #region problem
        @ExceptionHandler Object of(Problem p) {
            var body = ProblemDetail.forStatus(p.status);        // RFC 9457의 모양
            body.setType(URI.create("https://modutta.example/problems/" + p.code));
            body.setTitle(p.title);
            body.setProperty("next_action", p.next);             // 우리가 더한 칸
            return ResponseEntity.status(p.status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
        }
        // #endregion
        @ExceptionHandler Object noKey(MissingRequestHeaderException e) {
            return of(new Problem(HttpStatus.BAD_REQUEST, "missing-header", e.getHeaderName() + " 헤더가 필요해요", "FIX_REQUEST"));
        }
    }
}

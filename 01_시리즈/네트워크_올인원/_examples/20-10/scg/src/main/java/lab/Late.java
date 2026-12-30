package lab;

import java.net.http.HttpTimeoutException;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.ResourceAccessException;

/** 서비스가 늦으면 504, 연결도 안 되면 502로 답해요. 없으면 둘 다 500이에요. 실습에서 견주려고 --late=on일 때만 켜요 */
@RestControllerAdvice
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "late", havingValue = "on")
class Late {
    @ExceptionHandler
    ProblemDetail why(ResourceAccessException e) {
        boolean slow = e.getCause() instanceof HttpTimeoutException;
        return ProblemDetail.forStatus(slow ? 504 : 502);
    }
}

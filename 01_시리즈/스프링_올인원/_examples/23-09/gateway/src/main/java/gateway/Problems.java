package gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;

@RestControllerAdvice
class Problems {
    /** 안쪽이 꺼졌거나 너무 오래 조용해요. */
    @ExceptionHandler
    ProblemDetail noAnswer(ResourceAccessException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "잠시 쉬고 있어요. 조금 뒤에 다시 와 주세요");
    }
}

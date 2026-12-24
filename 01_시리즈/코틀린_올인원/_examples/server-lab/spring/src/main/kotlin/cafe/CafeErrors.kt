package cafe

import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

class TooManyCups(max: Int) : RuntimeException("한 번에 ${max}잔까지예요")

@RestControllerAdvice
class CafeErrors {
    @ExceptionHandler
    fun tooMany(cause: TooManyCups): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, cause.message.orEmpty())
}

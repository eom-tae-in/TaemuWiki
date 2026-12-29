package pebble.web;

import pebble.auth.ForbiddenTenantException;
import pebble.bike.BikeNotFoundException;
import pebble.bike.BikeUnavailableException;
import pebble.bike.KeyReusedException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 업무 예외를 약속한 상태 코드와 오류 코드로 바꿔요. DB 오류 문장은 밖으로 내보내지 않아요. */
@RestControllerAdvice
class ApiErrors {

    // #region errors
    @ExceptionHandler ProblemDetail on(ForbiddenTenantException e) { return problem(HttpStatus.FORBIDDEN, "TENANT_FORBIDDEN", e.getMessage()); }
    @ExceptionHandler ProblemDetail on(BikeNotFoundException e) { return problem(HttpStatus.NOT_FOUND, "BIKE_NOT_FOUND", e.getMessage()); }
    @ExceptionHandler ProblemDetail on(BikeUnavailableException e) { return problem(HttpStatus.CONFLICT, "BIKE_UNAVAILABLE", "다른 사람이 먼저 확보했어요"); }
    @ExceptionHandler ProblemDetail on(KeyReusedException e) { return problem(HttpStatus.CONFLICT, "KEY_REUSED", e.getMessage()); }
    @ExceptionHandler ProblemDetail on(ConcurrencyFailureException e) { return problem(HttpStatus.SERVICE_UNAVAILABLE, "TRY_AGAIN", "요청이 몰리고 있어요. 같은 키로 다시 시도해 주세요"); }
    // #endregion

    private static ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }
}

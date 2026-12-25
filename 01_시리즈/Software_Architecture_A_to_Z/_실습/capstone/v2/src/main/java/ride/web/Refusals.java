package ride.web;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import ride.login.Who.NotAllowed;
import ride.rental.Refused;

/** 거절을 HTTP로 옮겨요. retry는 이용자의 앱이 안전하게 할 수 있는 일이에요. */
@RestControllerAdvice
class Refusals {
    //#region map
    enum Retry { SAME_REQUEST_OK, CHECK_STATUS, DO_NOT_RETRY }

    @ExceptionHandler ResponseEntity<ProblemDetail> refused(Refused e) {
        return switch (e.why()) {
            case NO_RENTAL, NO_COMMAND ->
                    say(404, e.why().name(), Retry.DO_NOT_RETRY, e);
            case BAD_EVIDENCE ->
                    say(422, e.why().name(), Retry.DO_NOT_RETRY, e);
            case NOT_RIDING, RETURN_CONFLICT ->
                    say(409, e.why().name(), Retry.CHECK_STATUS, e);
            case KEY_REUSED, REGION_STOPPED, BIKE_NOT_READY ->
                    say(409, e.why().name(), Retry.DO_NOT_RETRY, e);
        };
    }
    //#endregion
    @ExceptionHandler ResponseEntity<ProblemDetail> notAllowed(NotAllowed e) { return say(e.status, e.code, Retry.DO_NOT_RETRY, e); }

    @ExceptionHandler ResponseEntity<ProblemDetail> broken(org.springframework.dao.DataAccessException e) { return say(503, "TRY_LATER", Retry.SAME_REQUEST_OK, new RuntimeException("잠시 뒤 같은 요청을 다시 해 주세요")); }

    private static ResponseEntity<ProblemDetail> say(int status, String code, Retry retry, RuntimeException e) {
        var p = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), e.getMessage()); p.setProperty("code", code); p.setProperty("retry", retry);
        return ResponseEntity.status(status).body(p);
    }
}

package bike.web;

import bike.approval.Refused;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.*;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/** 오류를 약속한 모양 {"code": …}로 바꿔요. */
@RestControllerAdvice
class ApiErrors {
    record Body(String code) {}

    // #region errors
    @ExceptionHandler(Refused.class)
    ResponseEntity<Body> refused(Refused e) {
        var status = e.code == Refused.Code.BIKE_NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
        return ResponseEntity.status(status).body(new Body(e.code.name()));
    }
    @ExceptionHandler({MethodArgumentNotValidException.class, HandlerMethodValidationException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Body invalid() { return new Body("INVALID_INPUT"); }

    @ExceptionHandler(HttpMessageNotReadableException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    Body unreadable() { return new Body("UNREADABLE_BODY"); }

    @ExceptionHandler(MissingRequestHeaderException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    Body noKey() { return new Body("KEY_REQUIRED"); }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class) @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    Body notJson() { return new Body("JSON_ONLY"); }
    // #endregion
}

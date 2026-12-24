package bike.web;

import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 원본이 말이 없을 때 조회가 주는 답. 자세한 오류는 기록에만 남겨요. */
@RestControllerAdvice
class Trouble {
    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<Map<String, String>> later(RuntimeException e) { return ResponseEntity.status(503).header("Retry-After", "2").body(Map.of("why", "TRY_LATER")); }
}

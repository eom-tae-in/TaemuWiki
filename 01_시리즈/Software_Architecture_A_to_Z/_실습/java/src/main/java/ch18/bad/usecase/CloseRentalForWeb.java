package ch18.bad.usecase;

import ch18.bad.db.TableStoreDirect;
import java.time.Instant;
import org.springframework.http.ResponseEntity;

//#region leak
/** 유스케이스가 HTTP 응답을 만들고, 표를 다루는 클래스를 바로 알아요. */
public final class CloseRentalForWeb {
    private final TableStoreDirect store;
    public CloseRentalForWeb(TableStoreDirect store) { this.store = store; }

    public ResponseEntity<String> close(String id, Instant at) {
        var rental = store.load(id);
        if (rental.closedAt() != null && !rental.closedAt().equals(at))
            return ResponseEntity.status(409).body("이미 반납함");
        store.save(id, at);
        return ResponseEntity.ok("반납됨");
    }
}
//#endregion

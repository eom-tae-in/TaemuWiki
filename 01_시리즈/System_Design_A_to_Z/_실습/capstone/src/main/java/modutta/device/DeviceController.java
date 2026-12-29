package modutta.device;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import modutta.rental.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.json.JsonMapper;

/** 장치가 결과를 알려 오는 곳. 이용자용 주소와 떼어 두고, 서명이 맞는 것만 받아요. */
@RestController
class DeviceController {
    private final JdbcClient db; private final RentalService rides; private final DeviceSettings set; private final JsonMapper json;
    DeviceController(JdbcClient db, RentalService rides, DeviceSettings set, JsonMapper json) { this.db = db; this.rides = rides; this.set = set; this.json = json; }

    record Report(String commandId, String bikeId, long generation, String result) {}   // UNLOCKED, LOCKED

    // #region report
    @Transactional
    @PostMapping("/internal/device/reports")
    public ResponseEntity<String> report(@RequestHeader("X-Signature") String sign, @RequestBody byte[] raw) throws GeneralSecurityException {
        var mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(set.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        if (!MessageDigest.isEqual(mac.doFinal(raw), HexFormat.of().parseHex(sign))) return ResponseEntity.status(401).build();
        var r = json.readValue(raw, Report.class);
        long command = Long.parseLong(r.commandId().substring(1));
        // 번호와 세대가 모두 맞는 명령의 대여만 찾아요
        var ride = db.sql("SELECT ride_id FROM lock_commands WHERE id = ? AND generation = ?").params(command, r.generation()).query(Long.class).optional();
        if (ride.isEmpty()) return ResponseEntity.ok("STALE");
        if (r.result().equals("LOCKED")) return ResponseEntity.ok(rides.confirmReturn(ride.get()) ? "APPLIED" : "NO_CHANGE");
        db.sql("UPDATE lock_commands SET status = 'CONFIRMED', confirmed_at = coalesce(confirmed_at, now()) WHERE id = ?").param(command).update();
        return ResponseEntity.ok(rides.move(ride.get(), RideState.ACTIVE) ? "APPLIED" : "NO_CHANGE");   // 중복이나 뒤늦은 확인
    }
    // #endregion
}

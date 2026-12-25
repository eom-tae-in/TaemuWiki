package ride.device;

import org.springframework.web.bind.annotation.*;
import ride.rental.DeviceReports;

/** 모의 자물쇠. 진짜 장치 대신 시험이 결과를 알려 줘요. */
@RestController
class MockLock {
    record Result(String tenant, String command, DeviceReports.Outcome outcome) { }
    private final DeviceReports rental;
    MockLock(DeviceReports rental) { this.rental = rental; }

    @PostMapping("/device/results") Object result(@RequestBody Result r) { return java.util.Map.of("status", rental.accept(r.tenant(), r.command(), r.outcome())); }
}

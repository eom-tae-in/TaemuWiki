package ride.lab;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.web.bind.annotation.*;
import ride.notice.Phone;

/** 진짜로 보내지 않는 가짜 전화. 받은 말을 외워 두고, 고장도 내 봐요. */
@RestController
class MockPhone implements Phone, LabReset {
    record Told(String tenant, String rider, String words) { }
    private final List<Told> told = new CopyOnWriteArrayList<>(); private volatile boolean down;

    @Override public void tell(String tenant, String rider, String words) {
        if (down) throw new IllegalStateException("전화 회사가 답하지 않아요");
        told.add(new Told(tenant, rider, words));
    }
    @GetMapping("/lab/phone") List<Told> told() { return told; }
    @PostMapping("/lab/phone") void down(@RequestBody Map<String, Boolean> b) { down = b.get("down"); }
    @Override public void reset() { told.clear(); down = false; }
}

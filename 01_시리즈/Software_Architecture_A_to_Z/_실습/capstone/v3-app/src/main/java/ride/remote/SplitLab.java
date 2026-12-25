package ride.remote;

import java.util.*;
import org.springframework.web.bind.annotation.*;

/** 분리한 판에만 있는 실습용 문. 새 표를 비우고, 빠진 번호 채우기를 잠깐 꺼 볼 수 있어요. */
@RestController
class SplitLab implements ride.lab.LabReset {
    private final SplitStore store;
    SplitLab(SplitStore store) { this.store = store; }

    @Override public void reset() {
        for (var t : List.of("reward_owner", "wallet_change", "shadow_check")) store.db.update("DELETE FROM " + t);
        WalletView.catchUp = true;
    }
    @PostMapping("/lab/catch-up") void catchUp(@RequestBody Map<String, Boolean> b) { WalletView.catchUp = b.get("on"); }
}

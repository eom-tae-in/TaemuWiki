package moduta;

import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 누가 어느 지역에서 승인할 수 있는지. 실습에서는 정해 두고, 실제로는 로그인 정보와 권한 표에서 가져와요. */
@Component
public class Permissions {
    private static final Map<String, Set<String>> ALLOWED = Map.of("U1", Set.of("A"), "U2", Set.of("A"));
    private final int extra;                                       // 35장의 부하 시험만 써요. 지역 A의 P1부터 P100까지
    Permissions(@Value("${moduta.extra-riders:0}") int extra) { this.extra = extra; }
    void check(String tenantId, String riderId) {
        if (extra > 0 && tenantId.equals("A") && riderId.matches("P[1-9][0-9]{0,2}") && Integer.parseInt(riderId.substring(1)) <= extra) return;
        if (!ALLOWED.getOrDefault(riderId, Set.of()).contains(tenantId)) throw new Refused(Refused.Reason.FORBIDDEN);
    }
}

package ch17;

import lab.*;
import lab.Bikes.Snap;

import static lab.Lab.*;

/** A03~A06. 문지기가 막는 것과 막지 못하는 것을 차례로 봐요. */
public class GuardCases {
    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd17g", 4); var lab = Lab.redis()) {
            var bikes = new Bikes(db); var redis = lab.cmd(); var guard = new Guard(redis);
            String snap = "lab05:{A:B17}:snap", rev = "lab05:{A:B17}:rev";
            guard.seed("A", "B17", 7);

            say("A03 새 버전을 본 뒤에 늦은 7이 오면");
            var late = bikes.read("A", "B17");
            bikes.approve("A", "B17", 7);
            step("advance 8", guard.advance("A", "B17", 8), "ADVANCED");
            step("fill 7:AVAILABLE", guard.fill("A", "B17", late), "STALE");
            step("fill 8:HELD", guard.fill("A", "B17", bikes.read("A", "B17")), "FILLED");
            say("   화면이 보는 값: %s", guard.read("A", "B17"));

            say("A04 중복, 역순, 다른 본문, 앞선 버전");
            long until = redis.pexpiretime(snap);
            pause(30);
            step("advance 8 한 번 더", guard.advance("A", "B17", 8), "UNCHANGED");
            step("fill 8:HELD 한 번 더", guard.fill("A", "B17", new Snap(8, "HELD")), "UNCHANGED");
            step("advance 7", guard.advance("A", "B17", 7), "STALE");
            step("fill 8:AVAILABLE", guard.fill("A", "B17", new Snap(8, "AVAILABLE")), "CONFLICT");
            step("fill 9:AVAILABLE", guard.fill("A", "B17", new Snap(9, "AVAILABLE")), "AHEAD");
            say("   값 %s, 끝나는 시각이 그대로인가: %s", guard.read("A", "B17"), until == redis.pexpiretime(snap));
            check(until, redis.pexpiretime(snap), "만료 시각");

            say("A05 버전 기억만 사라지면");
            redis.del(rev);
            say("   남은 스냅샷 %s, 화면이 보는 값 %s", redis.get(snap), guard.read("A", "B17"));
            step("fill 7:AVAILABLE", guard.fill("A", "B17", late), "NEED_REBUILD");

            say("A06 원본은 9인데 변경 소식이 아직 안 왔으면");
            guard.seed("A", "B17", 8);
            var old = bikes.read("A", "B17");
            bikes.flip("A", "B17");                                // 반납해서 9:AVAILABLE. advance는 아직이에요
            step("fill 8:HELD", guard.fill("A", "B17", old), "FILLED");
            say("   원본 %s, 화면이 보는 값 %s", bikes.read("A", "B17"), guard.read("A", "B17"));
            say("   옛 화면으로 승인: 바꾼 행 %d", bikes.approve("A", "B17", 8));
            step("늦게 온 advance 9", guard.advance("A", "B17", 9), "ADVANCED");
            step("fill", guard.fill("A", "B17", bikes.read("A", "B17")), "FILLED");
            say("   화면이 보는 값: %s", guard.read("A", "B17"));
        }
    }
    static void step(String did, String got, String want) {
        say("   %-22s → %s", did, got);
        check(want, got, did);
    }
}

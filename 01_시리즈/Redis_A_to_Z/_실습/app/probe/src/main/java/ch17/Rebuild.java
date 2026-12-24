package ch17;

import lab.*;

import static lab.Lab.*;

/** 버전 기억을 다시 세우는 동안에도 승인은 계속돼요. 한 번 읽고 심기만 하면 그사이의 변경을 놓쳐요. */
public class Rebuild {
    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd17r", 4)) {
            var bikes = new Bikes(db);
            for (boolean again : new boolean[]{false, true}) {
                db.run("UPDATE bike SET bike_state='AVAILABLE', version_no=7");
                try (var lab = Lab.redis()) {
                    var guard = new Guard(lab.cmd());
                    say(again ? "심은 다음에 원본을 한 번 더 확인하면" : "한 번 읽고 심기만 하면");
                    // #region rebuild
                    var base = bikes.read("A", "B17");                          // 복구가 7을 읽었어요
                    bikes.approve("A", "B17", 7);                               // 그사이 승인. 원본은 8
                    String lost = guard.advance("A", "B17", 8);                 // 소식이 왔지만 심기 전이에요
                    guard.seed("A", "B17", base.version());                     // 이제 7을 심어요
                    if (again) {
                        var now = bikes.read("A", "B17");                       // 심은 다음에 다시 읽어서
                        guard.advance("A", "B17", now.version());               // 그사이 바뀐 만큼 올려요
                    }
                    // #endregion
                    say("   심기 전에 온 advance 8: %s", lost);
                    say("   늦은 7의 저장: %s", guard.fill("A", "B17", base));
                    say("   원본 %s, 화면이 보는 값 %s", bikes.read("A", "B17"), guard.read("A", "B17"));
                }
            }
        }
    }
}

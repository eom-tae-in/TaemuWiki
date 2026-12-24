package ch22;

import lab.*;

import static lab.Lab.*;

/** 임대가 끝난 A가 놓을 때, 방법마다 B의 임대는 어떻게 되나요? */
public class Gap {
    static final String KEY = "lab05:{A:B17}:lease";

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd(); var lease = new Lease(redis, KEY);
            for (String way : new String[]{"그냥 지우기", "읽어서 확인, 따로 지우기", "확인과 삭제를 한 번에"}) {
                redis.del(KEY);
                check(lease.take("owner-A", 200), "A가 잡아요");
                String gone;
                if (way.startsWith("읽어서")) {
                    String who = redis.get(KEY);                       // 아직 내 것이네요
                    pause(250); check(lease.take("owner-B", 30_000), "B가 잡아요");
                    gone = "확인 때 " + who + ", 지운 수 " + redis.del(KEY);
                } else {
                    pause(250); check(lease.take("owner-B", 30_000), "B가 잡아요");
                    gone = "지운 수 " + (way.startsWith("그냥") ? redis.del(KEY) : lease.free("owner-A") ? 1 : 0);
                }
                String who = redis.get(KEY);
                say("%s %s → 남은 주인 %s, C 잡기 %s", pad(way, 26), gone, who, lease.take("owner-C", 30_000));
            }
        }
    }
}

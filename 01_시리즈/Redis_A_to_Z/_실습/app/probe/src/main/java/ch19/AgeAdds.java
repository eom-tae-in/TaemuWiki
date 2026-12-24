package ch19;

import lab.*;

import static lab.Lab.*;

/** 두 단계의 유효기간은 더해져요. Redis 2초, 서버 안 2초면 화면의 값은 몇 초 전 것까지 나오나요? */
public class AgeAdds {
    public static void main(String[] args) throws Exception {
        String key = "lab05:{A:B17}:info";
        try (var lab = Lab.redis()) {
            var plain = new TwoLevel(lab.cmd(), 2000, 2000);
            new TwoLevel(lab.cmd(), 1, 2000).read(key, () -> "7:AVAILABLE");     // 다른 서버가 먼저 채웠어요
            pause(1800);                                                         // Redis에서 거의 끝나 갈 때
            plain.read(key, () -> "8:HELD");                                     // 내 서버로 가져와요
            pause(1800);
            String v = plain.read(key, () -> "8:HELD");
            say("저마다 2초:            %s, 원본에서 읽은 지 %.1f초", TwoLevel.body(v), TwoLevel.age(v) / 1000.0);
            check(TwoLevel.age(v) > 3000, "더해졌어요");

            lab.cmd().del(key);
            new TwoLevel(lab.cmd(), 1, 2000).read(key, () -> "7:AVAILABLE");
            pause(1800);
            var limit = new TwoLevel(lab.cmd(), 2000, 2000);
            readWithin(limit, key, 2000);
            pause(1800);
            v = readWithin(limit, key, 2000);
            say("읽은 시각부터 2초까지만: %s, 원본에서 읽은 지 %.1f초", TwoLevel.body(v), TwoLevel.age(v) / 1000.0);
            check(TwoLevel.age(v) <= 2000, "한도 안이에요");
        }
    }
    // #region within
    static String readWithin(TwoLevel c, String key, long mostMs) {
        String v = c.read(key, () -> "8:HELD");
        if (TwoLevel.age(v) <= mostMs) return v;      // 어느 단계에서 왔든 나이로 판단해요
        c.near.invalidate(key);                       // 내 것만 지우고
        v = c.read(key, () -> "8:HELD");              // 아래 단계부터 다시 봐요
        if (TwoLevel.age(v) <= mostMs) return v;
        c.redis.del(key); c.near.invalidate(key);
        return c.read(key, () -> "8:HELD");
    }
    // #endregion
}

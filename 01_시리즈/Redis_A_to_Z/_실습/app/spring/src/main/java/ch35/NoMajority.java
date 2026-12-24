package ch35;

import lab.Sentinels;

import static lab.Lab.*;

/** 정족수는 1인데 Sentinel 셋 가운데 둘이 꺼져 있어요. 장애 전환이 되나요? */
public class NoMajority {
    public static void main(String[] args) {
        for (boolean lonely : new boolean[]{false, true})
            try (var s = new Sentinels(1)) {
                if (lonely) { s.signal(s.sentinel[1], "KILL"); s.signal(s.sentinel[2], "KILL"); pause(200); }
                long t = System.currentTimeMillis(); s.signal(s.redis[0], "KILL"); pause(lonely ? 14_000 : 4_000);
                var words = s.events(t).stream().map(e -> e.what().split(" ")[0]).toList();
                say("살아 있는 Sentinel %d대, 정족수 1", lonely ? 1 : 3);
                say("   꺼졌다고 판단: %s, 대표로 뽑힘: %s, 뽑히지 못해 그만둠: %s", yes(words.contains("+odown")), yes(words.contains("+elected-leader")), yes(words.contains("-failover-abort-not-elected")));
                say("   지금 주 노드: %s", s.primary(s.sentinel[0]) == s.redis[1] ? "이어받은 복제본" : "꺼진 옛 주소 그대로");
            }
    }
    static String yes(boolean b) { return b ? "네" : "아니요"; }
}

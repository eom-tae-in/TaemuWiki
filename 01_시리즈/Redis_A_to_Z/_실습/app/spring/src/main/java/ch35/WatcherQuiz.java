package ch35;

import lab.Sentinels;

import static lab.Lab.*;

/** 연습문제 35. Sentinel이 두 대뿐이에요. 하나가 주 노드와 같은 서버에 있었고, 그 서버가 통째로 꺼졌어요. */
public class WatcherQuiz {
    public static void main(String[] args) {
        for (int watchers : new int[]{2, 3})
            try (var s = new Sentinels(watchers, 1)) {
                long t = System.currentTimeMillis(); s.signal(s.sentinel[1], "KILL"); s.signal(s.redis[0], "KILL"); pause(7_000);
                var words = s.events(t).stream().map(e -> e.what().split(" ")[0]).toList();
                say("Sentinel %d대 가운데 1대와 주 노드가 함께 꺼짐: 중단 판단 %s, 지금 주 노드 %s", watchers,
                        words.contains("+odown") ? "함" : "못 함", s.primary(s.sentinel[0]) == s.redis[1] ? "이어받은 복제본" : "꺼진 옛 주소 그대로");
            }
    }
}

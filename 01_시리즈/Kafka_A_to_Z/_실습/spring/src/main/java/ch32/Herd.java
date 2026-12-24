package ch32;

import static lab.Lab.*;

import java.util.*;
import org.springframework.util.backoff.ExponentialBackOff;

/** DB가 5초 멈췄어요. 그 순간 함께 실패한 60줄이 언제 다시 두드리는지 0.1초 칸으로 세요. */
public class Herd {
    public static void main(String[] args) {
        for (long jitter : new long[] {0, 500}) {
            // #region backoff
            var wait = new ExponentialBackOff(1000, 2.0);   // 1초, 2초, 4초, 8초 ...
            wait.setMaxInterval(8000);                      // 아무리 길어도 8초
            wait.setJitter(jitter);                         // 앞뒤로 흩뜨릴 폭(밀리초)
            // #endregion
            var perSlot = new TreeMap<Long, Integer>(); double last = 0;
            for (int worker = 0; worker < 60; worker++) {
                var next = wait.start(); long t = 0;
                while (t <= 5000) { t += next.nextBackOff(); perSlot.merge(t / 100, 1, Integer::sum); }
                last = Math.max(last, t / 1000.0);
            }
            var after = perSlot.tailMap(51L);              // DB가 돌아온 5초 뒤에 온 것만
            say("%s 두드린 순간(0.1초 칸) %d곳, 한 칸에 가장 많이 %d번",
                    wide(jitter == 0 ? "흩뜨리지 않음" : "앞뒤로 흩뜨림", 15), perSlot.size(), Collections.max(perSlot.values()));
            say("%s DB가 돌아온 뒤 처음 온 때 %.1f초, 마지막 %.1f초", wide("", 15), after.firstKey() / 10.0, last);
        }
    }
}

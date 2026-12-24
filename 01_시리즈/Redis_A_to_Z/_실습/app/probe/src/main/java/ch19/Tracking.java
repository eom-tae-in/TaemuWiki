package ch19;

import io.lettuce.core.TrackingArgs;
import io.lettuce.core.support.caching.*;
import lab.*;

import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import static lab.Lab.*;

/** 어떤 키를 읽어 갔는지 Redis가 기억했다가, 바뀌면 그 연결에 알려 주는 기능이에요. */
public class Tracking {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            String key = "lab05:{A:B17}:info";
            lab.cmd().setex(key, 60, "7:AVAILABLE");
            // #region tracking
            var near = new ConcurrentHashMap<String, String>();
            CacheFrontend<String, String> bikes = ClientSideCaching.enable(
                    CacheAccessor.forMap(near), lab.connect(), TrackingArgs.Builder.enabled());
            String first = bikes.get(key);                    // Redis에서 읽어 near에 넣어요
            // #endregion
            long before = gets(lab);
            for (int i = 0; i < 1000; i++) bikes.get(key);
            say("처음 %s, 그 뒤 1,000번 읽는 동안 Redis가 받은 GET: %d번", first, gets(lab) - before);
            say("Redis가 기억하는 키: %s", stat(lab, "tracking_total_keys"));
            lab.cmd().setex(key, 60, "8:HELD");               // 다른 연결이 바꿔요
            pause(100);
            say("바뀐 뒤 서버 안: %s, 다시 읽으면: %s", near.get(key), bikes.get(key));
            check("8:HELD", bikes.get(key), "새 값");
        }
    }
    static long gets(Lab lab) {
        var m = Pattern.compile("cmdstat_get:calls=(\\d+)").matcher(lab.cli("INFO", "commandstats"));
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }
    static String stat(Lab lab, String name) {
        return lab.cli("INFO", "stats").lines().filter(l -> l.startsWith(name)).findFirst().orElse("?").strip();
    }
}

package ch09;

import io.lettuce.core.KeyScanCursor;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.ScriptOutputType;
import lab.Lab;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

import static lab.Lab.*;

/** SCAN으로 키를 끝까지 훑어, 넣은 목록과 맞는지 대조해요. */
public class ScanWhole {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            var expected = new TreeSet<String>();
            for (int i = 1; i <= 1000; i++) expected.add("lab05:{A:S" + i + "}:info");
            seed(lab);

            // #region scan
            Set<String> seen = new HashSet<>();
            int calls = 0, empty = 0, returned = 0;
            var args1 = ScanArgs.Builder.matches("lab05:{A:*").limit(100);
            ScanCursor cursor = ScanCursor.INITIAL;
            do {
                KeyScanCursor<String> page = redis.scan(cursor, args1);
                calls++;
                returned += page.getKeys().size();
                if (page.getKeys().isEmpty()) empty++;       // 비어도 끝난 것이 아니에요
                seen.addAll(page.getKeys());                 // 겹쳐 올 수 있어 집합에 모아요
                cursor = page;
            } while (!cursor.isFinished());                  // 커서가 0이면 끝
            // #endregion
            say("조용할 때: %d번 불러 %d개 받음, 겹친 것 %d개, 빈 답 %d번, 빠진 것 %d개",
                    calls, returned, returned - seen.size(), empty, missing(expected, seen));
            check(0, missing(expected, seen), "처음부터 끝까지 있던 키는 빠지지 않아요");

            // 훑는 동안 절반을 지우고 새로 넣어요
            seen.clear(); returned = 0; calls = 0;
            cursor = ScanCursor.INITIAL;
            do {
                KeyScanCursor<String> page = redis.scan(cursor, args1);
                calls++;
                returned += page.getKeys().size();
                seen.addAll(page.getKeys());
                cursor = page;
                if (calls == 20) redis.eval("""
                        for i=501,1000 do redis.call('DEL','lab05:{A:S'..i..'}:info') end
                        for i=1,60000 do redis.call('SET','lab05:{y'..i..'}:v','1') end
                        for i=2001,2500 do redis.call('SET','lab05:{A:S'..i..'}:info','1') end""", ScriptOutputType.STATUS);
            } while (!cursor.isFinished());
            var stay = new TreeSet<String>(); var gone = new TreeSet<String>(); var fresh = new TreeSet<String>();
            for (int i = 1; i <= 500; i++) stay.add("lab05:{A:S" + i + "}:info");
            for (int i = 501; i <= 1000; i++) gone.add("lab05:{A:S" + i + "}:info");
            for (int i = 2001; i <= 2500; i++) fresh.add("lab05:{A:S" + i + "}:info");
            say("바뀌는 동안: %d번 불러 %d개 받음, 겹친 것 %d개", calls, returned, returned - seen.size());
            say("  내내 있던 500개 가운데 빠진 것: %d개", missing(stay, seen));
            say("  도중에 지운 500개 가운데 나온 것: %d개", 500 - missing(gone, seen));
            say("  도중에 넣은 500개 가운데 나온 것: %d개", 500 - missing(fresh, seen));
            check(0, missing(stay, seen), "내내 있던 키는 빠지지 않아요");
        }
    }

    static int missing(Set<String> want, Set<String> seen) {
        return (int) want.stream().filter(k -> !seen.contains(k)).count();
    }

    static void seed(Lab lab) {
        lab.cmd().eval("""
                for i=1,20000 do redis.call('SET','lab05:{x'..i..'}:v','1') end
                for i=1,1000 do redis.call('SET','lab05:{A:S'..i..'}:info','1') end""", ScriptOutputType.STATUS);
    }
}

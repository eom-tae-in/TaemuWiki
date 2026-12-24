package ch12;

import lab.Lab;
import lab.Raw;

import java.util.HashSet;

import static lab.Lab.*;

/** 같은 키를 2만 번 읽는 묶음을 보내는 동안, 다른 연결이 그 값을 계속 바꿔요. 묶음 안에서 값이 몇 가지로 보이나요? */
public class CutIn {
    static final int N = 20_000;
    static volatile boolean on = true;

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            String key = "lab05:{A:S1}:left";
            lab.cmd().set(key, "0");
            var other = Thread.ofPlatform().start(() -> {
                try (var b = new Raw(lab.port)) { while (on) b.ask("INCR", key); }
                catch (Exception e) { throw new IllegalStateException(e); }
            });
            pause(200);
            try (var a = new Raw(lab.port)) {
                for (int n : new int[]{10, 100, 1000, N}) {
                    var seen = new HashSet<String>();
                    for (int i = 0; i < n; i++) a.put("GET", key);
                    a.flush();
                    for (int i = 0; i < n; i++) seen.add(a.take());
                    say("파이프라인에 GET %,6d개: 본 값 %,d가지", n, seen.size());
                }
                a.put("MULTI");
                for (int i = 0; i < N; i++) a.put("GET", key);
                a.put("EXEC").flush();
                for (int i = 0; i < N + 1; i++) a.take();                         // OK와 QUEUED
                String all = a.take();
                int kinds = new HashSet<>(java.util.List.of(all.substring(1, all.length() - 1).split(", "))).size();
                say("MULTI 안에 GET %,6d개: 본 값 %,d가지", N, kinds);
                check(1, kinds, "MULTI 안에서는 한 가지");
            }
            on = false; other.join();
        }
    }
}

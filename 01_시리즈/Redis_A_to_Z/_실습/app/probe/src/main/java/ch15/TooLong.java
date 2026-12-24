package ch15;

import lab.Lab;
import lab.Raw;

import static lab.Lab.*;

/** 끝나지 않는 스크립트가 도는 동안 다른 요청은 무엇을 받나요? */
public class TooLong {
    public static void main(String[] args) throws Exception {
        for (boolean wrote : new boolean[]{false, true}) {
            try (var lab = Lab.redis("--busy-reply-threshold", "200"); var a = new Raw(lab.port); var b = new Raw(lab.port); var c = new Raw(lab.port)) {
                say(wrote ? "값을 하나 쓴 다음 끝없이 돌면" : "읽기만 하며 끝없이 돌면");
                a.put("EVAL", (wrote ? "redis.call('SET',KEYS[1],1) " : "") + "while true do end", "1", "lab05:{A}:x").flush();
                pause(20);
                long t = System.nanoTime();
                String first = b.ask("GET", "lab05:{A}:y");
                say("   옆 연결의 GET: %.0fms 기다린 뒤 %s", (System.nanoTime() - t) / 1e6, first);
                say("   SCRIPT KILL: %s", c.ask("SCRIPT", "KILL"));
                if (!wrote) { say("   끊긴 스크립트가 받은 답: %s", a.take()); say("   옆 연결의 GET: %s", b.ask("GET", "lab05:{A}:y")); }
                else { c.put("SHUTDOWN", "NOSAVE").flush(); pause(500); say("   SHUTDOWN NOSAVE 뒤 PING: %s", told(() -> new Raw(lab.port).ask("PING"))); }
            }
        }
    }
}

package ch12;

import lab.Lab;
import lab.Raw;
import lab.Relay;

import java.io.IOException;

import static lab.Lab.*;

/** 포인트를 1씩 천 번 더하는 묶음을 보내고, 답이 오는 도중에 연결을 끊어요. */
public class LostReplies {
    static final int N = 1000;

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var road = new Relay(lab.port, 0)) {
            String key = "lab05:{A:U1}:point";
            road.cutAfterReply(2000);                      // 답을 2,000바이트만 돌려보내요
            int got = 0;
            try (var app = new Raw(road.port())) {
                for (int i = 0; i < N; i++) app.put("INCR", key);
                app.flush();
                for (; got < N; got++) app.take();
            } catch (IOException e) { say("앱: 답 %d개를 받고 끊겼어요 (%s)", got, e.getClass().getSimpleName()); }
            pause(200);
            int server = Integer.parseInt(lab.cmd().get(key));
            say("서버: %,d번 더했어요. 앱이 결과를 모르는 것 %d개", server, server - got);
            check(server > got, "모르는 것이 있어요");

            road.cutAfterReply(Long.MAX_VALUE);
            try (var app = new Raw(road.port())) {         // 못 받은 만큼 다시 보내면
                for (int i = got; i < N; i++) app.put("INCR", key);
                app.flush();
                for (int i = got; i < N; i++) app.take();
            }
            say("못 받은 %d개를 다시 보낸 뒤: %s점 (기대 %,d점)", N - got, lab.cmd().get(key), N);
        }
    }
}

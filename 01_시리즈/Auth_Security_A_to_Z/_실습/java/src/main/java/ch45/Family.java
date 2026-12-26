package ch45;

import static kit.Kit.*;
import static ride.Families.*;
import static ride.Trip.random;

import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;

/** H02~H04: 응답을 못 받았을 때, 두 연결이 함께 왔을 때, 새 줄을 못 적었을 때. 진짜 PostgreSQL이에요. */
public class Family {
    static final int[] W = {38, 24, 12, 12};
    static void state(Connection c, String what, String answer) { row(W, what, answer, live(c, "phone") + "개", live(c, "tablet") + "개"); }
    static void head(String title) { say(""); row(W, title, "답", "전화기", "태블릿"); }

    public static void main(String[] args) throws Exception {
        try (var a = pg(); var b = pg(); var look = pg()) {
            String only = args.length > 0 ? args[0] : "";
            if (only.isEmpty() || only.equals("H02")) {
                create(a); String p0 = open(a, "phone", "u1", "phone", 90), t0 = open(a, "tablet", "u1", "tablet", 90), p1 = random();
                if (only.isEmpty()) row(W, "응답이 사라짐", "답", "전화기", "태블릿"); else head("응답이 사라짐");
                state(a, "전화기가 갱신, 답은 오다가 사라짐", rotate(a, p0, p1)); state(a, "못 받은 앱이 옛 것으로 다시", rotate(a, p0, random())); state(a, "사라진 답에 있던 새 토큰", rotate(a, p1, random())); state(a, "태블릿의 갱신", rotate(a, t0, random()));
            }
            if (only.isEmpty() || only.equals("H03")) {
                int turned = 0, closed = 0, left = 0, n = 50; var pool = Executors.newFixedThreadPool(2);
                for (int i = 0; i < n; i++) {
                    create(look); String p = open(look, "phone", "u1", "phone", 90); var gate = new CyclicBarrier(2);
                    var x = pool.submit(() -> { gate.await(); return rotate(a, p, random()); }); var y = pool.submit(() -> { gate.await(); return rotate(b, p, random()); });
                    for (String s : List.of(x.get(), y.get())) { if (s.equals("바꿈")) turned++; if (s.startsWith("다시")) closed++; } left += Integer.parseInt(live(look, "phone"));
                }
                pool.shutdown(); int[] v = {38, 10}; say(""); row(v, "두 연결이 같은 토큰을 함께(" + n + "번)", ""); row(v, "바꿈", turned + "번"); row(v, "다시 씀으로 닫음", closed + "번"); row(v, "끝난 뒤 쓸 수 있는 줄", left + "개");
            }
            if (only.isEmpty() || only.equals("H04")) {
                create(a); String p0 = open(a, "phone", "u1", "phone", 90); open(a, "tablet", "u1", "tablet", 90); head("새 줄을 못 적음");
                state(a, "이미 있는 값이라 적기가 실패", attempt(() -> rotate(a, p0, p0)).startsWith("실패") ? "오류, 되돌림" : "됨"); state(a, "같은 토큰으로 다시", rotate(a, p0, random()));
            }
        }
    }
}

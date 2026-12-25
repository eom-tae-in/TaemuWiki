package ch47;

import static kit.Kit.*;

import java.util.concurrent.atomic.AtomicInteger;

/** 1초에 한 번 부르는 하루의 한 토막. 상대는 4초부터 17초 전까지 아파요. 시계는 손으로 돌려요. */
public class BreakerDay {
    public static void main(String[] args) {
        var b = new Breaker(3, 5000); var line = new StringBuilder(); var without = 0; var real = new AtomicInteger();
        for (int s = 0; s < 24; s++) {
            b.now = s * 1000; int second = s; int before = real.get(); boolean sick = s >= 4 && s < 17; if (sick) without++;
            String got = b.call(() -> { real.incrementAndGet(); if (second >= 4 && second < 17) throw new IllegalStateException(); return "O"; }, "x");
            line.append(real.get() == before ? "-" : got);
        }
        say("1초마다 한 번씩, 24번"); say("결과  %s", line); say("\nO 됨, x 불렀지만 실패, - 부르지 않고 바로 빈칸");
        say("아픈 13초 동안 상대에게 간 부름: 차단기가 없으면 %d번, 있으면 %d번", without, line.chars().filter(c -> c == 'x').count());
    }
}

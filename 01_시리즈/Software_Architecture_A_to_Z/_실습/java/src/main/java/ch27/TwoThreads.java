package ch27;

import static kit.Kit.*;

import java.util.*;
import java.util.concurrent.*;
import kit.Ride;

/** 기준 코드(H2)에서 두 스레드가 같은 대여를 다른 사건 번호로 동시에 닫아요. 서른 번 되풀이해요. */
public class TwoThreads {
    public static void main(String[] args) throws Exception {
        try (var r = new Ride(); var pool = Executors.newFixedThreadPool(2)) {
            int same = 0, one = 0; var winners = new TreeMap<String, Integer>();
            for (int i = 0; i < 30; i++) {
                r.reset(); var gate = new CyclicBarrier(2); var jobs = new ArrayList<Future<String>>();
                for (String e : List.of("E1", "E2")) jobs.add(pool.submit(() -> { gate.await(); return r.returns.close("A", "R1", e, Ride.BEFORE).eventId(); }));
                String a = jobs.get(0).get(), b = jobs.get(1).get(); if (a.equals(b)) same++; if (r.waiting("A") == 1) one++; winners.merge(a, 1, Integer::sum);
            }
            say("30번 가운데 두 사람이 같은 사건 번호를 받음  %d번", same); say("30번 가운데 보낼 일이 한 건               %d번", one); say("이긴 번호가 E1과 E2로 갈렸나               %s", winners.size() == 2 ? "네" : "이번에는 " + winners.firstKey() + "만 이김");
        }
    }
}

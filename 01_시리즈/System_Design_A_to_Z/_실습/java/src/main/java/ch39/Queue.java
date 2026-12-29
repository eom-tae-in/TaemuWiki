package ch39;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 작업자 10명이 100ms씩, 그러니까 초당 100건을 해요. 10초 동안 초당 150건, 그다음 10초는 50건이 와요. 앱은 2초만 기다려요. 열에 셋은 대여, 나머지는 통계예요. */
public class Queue {
    record Ask(long at, boolean ride) { double age() { return (System.nanoTime() - at) / 1e9; } }
    enum Late { DO_IT, DROP } enum Rank { EQUAL, RIDE_FIRST }

    static String run(String name, int room, Late late, Rank rank) throws Exception {
        var queue = new LinkedBlockingDeque<Ask>(); var open = new AtomicBoolean(true);
        int[] good = new int[2], came = new int[2]; var waste = new AtomicInteger(); var dropped = new AtomicInteger(); var oldest = new DoubleAccumulator(Math::max, 0); int refused = 0;
        try (var many = Executors.newFixedThreadPool(10)) {
            for (int w = 0; w < 10; w++) many.submit(() -> {
                while (open.get() || !queue.isEmpty()) {
                    // #region worker
                    var ask = queue.poll(20, TimeUnit.MILLISECONDS);
                    if (ask == null) continue;
                    if (late == Late.DROP && ask.age() > 1.8) {     // 떠났거나 곧 떠나요
                        dropped.incrementAndGet(); continue;
                    }
                    Thread.sleep(100);                                    // 100ms짜리 일
                    // #endregion
                    oldest.accumulate(ask.age());
                    if (ask.age() <= 2) synchronized (good) { good[ask.ride ? 1 : 0]++; } else waste.incrementAndGet();
                } return null; });
            long t0 = System.nanoTime(), due = 0;
            for (int i = 0; i < 2000; i++) {
                due += i < 1500 ? 6_666_667 : 20_000_000; long ns = t0 + due - System.nanoTime(); if (ns > 0) TimeUnit.NANOSECONDS.sleep(ns);
                var ask = new Ask(System.nanoTime(), i % 10 < 3); came[ask.ride ? 1 : 0]++;
                // #region door
                boolean in = queue.size() < room;
                if (rank == Rank.RIDE_FIRST && !ask.ride)
                    in = queue.size() < room / 2;             // 통계는 반만 차도 돌려보내요
                if (in) queue.add(ask); else refused++;       // 503, 조금 뒤에
                // #endregion
            }
            open.set(false);
        }
        return "%s%,5d건   대여 %3d/%d   %,4d건 %,6d건   %5.1f초".formatted(pad(name, 26), good[0] + good[1], good[1], came[1], refused + dropped.get(), waste.get(), oldest.get());
    }
    public static void main(String[] a) throws Exception {
        say("대기열                    2초 안에 답함              거절·버림  헛일  가장 늦은 답");
        var all = new LinkedHashMap<String, Callable<String>>();
        all.put("1", () -> run("무제한", Integer.MAX_VALUE, Late.DO_IT, Rank.EQUAL)); all.put("2", () -> run("300건까지", 300, Late.DO_IT, Rank.EQUAL));
        all.put("3", () -> run("100건까지", 100, Late.DO_IT, Rank.EQUAL)); all.put("4", () -> run("무제한, 늦은 것 버리기", Integer.MAX_VALUE, Late.DROP, Rank.EQUAL)); all.put("5", () -> run("100건까지, 대여 먼저", 100, Late.DO_IT, Rank.RIDE_FIRST));
        try (var five = Executors.newFixedThreadPool(5)) { for (var f : five.invokeAll(all.values())) say("%s", f.get()); }      // 서로 다른 작업자라 함께 돌려도 돼요
    }
}

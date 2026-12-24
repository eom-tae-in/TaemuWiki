package ch18;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import lab.*;

/** C03: A가 한 건을 오래 붙들고 있다가 그룹에서 빠지고, B가 이어받은 뒤에 A의 늦은 쓰기가 도착해요. */
public class LateOwner {
    public static void main(String[] args) throws Exception { run(false); run(true); }

    static void run(boolean guard) throws Exception {
        String topic = topic("late-owner", 1), group = group("late-owner");
        try (var p = producer()) { send(p, topic, 0, "A:R1", "E1"); }
        var line = new ConcurrentLinkedQueue<String>();
        long t0 = System.nanoTime();
        java.util.function.Consumer<String> note = s -> line.add("%4.1f초  %s".formatted((System.nanoTime() - t0) / 1e9, s));
        var paidByB = new CountDownLatch(1);
        say("%s", guard ? "대여 번호가 기본키인 원장" : "막는 키가 없는 원장");
        try (var ledger = new Ledger(guard)) {
            Crew.Work work = (who, r) -> {
                note.accept(who.name + "가 " + r.offset() + "번을 받음. 그룹이 저장한 위치 " + Objects.requireNonNullElse(saved(group, topic, 0), "없음"));
                if (who.name.equals("A")) { paidByB.await(30, TimeUnit.SECONDS); Thread.sleep(300); }      // 느린 DB, 긴 GC, 외부 호출
                boolean fresh = ledger.pay(r.key(), who.name);
                note.accept(who.name + (fresh ? "가 200점을 지급함" : "의 지급은 이미 있는 대여라 막힘"));
                if (who.name.equals("B")) paidByB.countDown();
            };
            try (var crew = new Crew(topic, group, work, "max.poll.interval.ms", 3000, "session.timeout.ms", 6000, "heartbeat.interval.ms", 1000)) {
                var a = crew.join("A"); await(20, "A가 받음", () -> !line.isEmpty());
                var b = crew.join("B"); await(30, "A가 끝남", () -> a.failed != null);
                note.accept("A의 커밋 → " + a.failed.getClass().getSimpleName());
                await(10, "B의 커밋", () -> b.got == 1 && Long.valueOf(1).equals(saved(group, topic, 0)));
                line.forEach(s -> say("  %s", s));
                say("  저장한 위치 %d, 원장 %s, 잔액 %,d점", saved(group, topic, 0), ledger.rows(), ledger.balance());
            }
        }
    }
}

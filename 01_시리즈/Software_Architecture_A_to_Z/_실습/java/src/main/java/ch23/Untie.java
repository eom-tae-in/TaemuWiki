package ch23;

import static kit.Kit.*;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.modulith.core.ApplicationModules;

/** 서로 아는 두 모듈을 다섯 방법으로 풀고, 의존과 화면, 보상이 고장 났을 때를 견줘요. */
public class Untie {
    static final Instant AT = Instant.parse("2026-03-31T15:00:00Z");
    static final Runnable DOWN = () -> { throw new IllegalStateException("보상 고장"); };
    static final int[] W = {20, 40}; static final List<Runnable> LATER = new ArrayList<>();

    /** 판 하나를 새로 만들어 반납해요. broken이면 보상이 고장 나 있어요. */
    interface Version { Seen run(boolean broken); }
    record Seen(String screen, boolean closed) { }

    public static void main(String[] args) {
        row(W, "방법", "모듈이 아는 것", "순환");
        line("순환 그대로", "cycle", b -> { var r = new ch23.cycle.rental.CloseRental(); var p = new ch23.cycle.rewards.Points(); r.points = p; p.rentals = r; if (b) p.outage = DOWN; return see(() -> r.close("R1", AT), r.closed); });
        line("맡은 일 옮기기", "move", b -> { var r = new ch23.move.rental.CloseRental(); var p = new ch23.move.rewards.Points(r); if (b) p.outage = DOWN; var s = r.close("R1", AT); return new Seen(b ? s : "보상 화면에서 " + p.pay("R1") + "점", r.closedAt("R1").isPresent()); });
        line("약속 뒤집기", "invert", b -> { var p = new ch23.invert.rewards.Points(); if (b) p.outage = DOWN; var r = new ch23.invert.rental.CloseRental(p); return see(() -> r.close("R1", AT), r.closed); });
        line("중재자 두기", "mediator", b -> { var r = new ch23.mediator.rental.CloseRental(); var p = new ch23.mediator.rewards.Points(); if (b) p.outage = DOWN; var s = new ch23.mediator.receipt.ReturnScreen(r, p); return see(() -> s.close("R1", AT), r.closed); });
        line("이벤트 알리기", "event", b -> { try (var c = spring()) { var r = c.getBean(ch23.event.rental.CloseRental.class); if (b) c.getBean(ch23.event.rewards.Points.class).outage = DOWN; return see(() -> r.close("R1", AT), r.closed); } });
        line("한 모듈로 합치기", "merge", b -> { var r = new ch23.merge.ride.CloseRental(); if (b) r.outage = DOWN; return see(() -> r.close("R1", AT), r.closed); });
        say(""); row(new int[]{20, 24}, "방법", "평소의 화면", "보상이 고장 나면"); LATER.forEach(Runnable::run); say("");
        try (var c = spring()) {
            c.getBean(ch23.event.rental.CloseRental.class).close("R1", AT);
            say("이벤트를 알린 스레드 %s, 보상이 들은 스레드 %s", Thread.currentThread().getName(), c.getBean(ch23.event.rewards.Points.class).thread);
        }
    }
    static AnnotationConfigApplicationContext spring() { return new AnnotationConfigApplicationContext(ch23.event.rental.CloseRental.class, ch23.event.rewards.Points.class); }
    static Seen see(java.util.function.Supplier<String> close, Map<String, Instant> closed) { try { return new Seen(close.get(), closed.containsKey("R1")); } catch (RuntimeException e) { return new Seen("오류", closed.containsKey("R1")); } }
    static void line(String name, String pkg, Version v) {
        var ok = v.run(false); var down = v.run(true);
        row(W, name, known(new ClassFileImporter().importPackages("ch23." + pkg)), cyclic(pkg) ? "있음" : "없음");
        LATER.add(() -> row(new int[]{20, 24}, name, ok.screen(), down.screen().equals("오류") ? "반납 화면도 오류" : "반납됨, " + down.screen()));
    }
    static boolean cyclic(String pkg) { return ApplicationModules.of("ch23." + pkg).detectViolations().getMessages().stream().anyMatch(m -> m.contains("Cycle detected")); }
    static String known(JavaClasses cs) { var out = new TreeSet<String>(); for (var c : cs) for (var d : c.getDirectDependenciesFromSelf()) { var a = module(c.getPackageName()); var b = module(d.getTargetClass().getPackageName()); if (!a.isEmpty() && !b.isEmpty() && !a.equals(b)) out.add(a + "→" + b); } return out.isEmpty() ? "모듈 하나" : String.join(", ", out); }
    static String module(String p) { var s = p.split("\\."); return s.length > 2 && s[0].equals("ch23") ? s[2] : ""; }
}

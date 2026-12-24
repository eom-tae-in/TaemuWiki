package shop;

import org.mockito.*;
import org.mockito.exceptions.base.MockitoException;

import java.time.LocalDate;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 3~5절의 미니 구현이 보인 현상을 진짜 Mockito로 확인한다. 실행: mvn -q test-compile exec:exec */
public class MockitoLab {
    interface PaymentGateway { String charge(String orderId, long amount); boolean refund(String tx); int fee(); List<String> history(); Optional<String> last(); }
    interface Notifier { void send(String user, String text); }
    static class RealGateway implements PaymentGateway {
        final List<String> log = new ArrayList<>();
        public String charge(String id, long a) { log.add("진짜 결제 " + id); return "REAL-" + id; }
        public boolean refund(String tx) { return true; }
        public int fee() { return 30; }
        public List<String> history() { return log; }
        public Optional<String> last() { return Optional.empty(); }
    }
    static final class FinalCoupon { int percent() { return 10; } }
    record Point(int x) { }

    static void show(String label, Runnable r) {
        try { r.run(); System.out.println(label + " → (통과)"); }
        catch (Throwable e) {
            System.out.println(label + " → " + e.getClass().getSimpleName());
            String.valueOf(e.getMessage()).lines().filter(l -> !l.isBlank()).limit(9).forEach(l -> System.out.println("    | " + l.replaceAll("\\(MockitoLab.java:\\d+\\)", "(MockitoLab.java)")));
        }
    }

    public static void main(String[] args) {
        System.out.println("⑦ 기본 응답과 스텁");
        PaymentGateway pg = mock();                                   // Mockito 4.10+: 타입은 변수에서 추론
        System.out.printf("스텁 전: charge=%s, refund=%s, fee=%d, history=%s, last=%s%n", pg.charge("x", 1), pg.refund("t"), pg.fee(), pg.history(), pg.last());
        when(pg.charge("A-17", 9_000)).thenReturn("TX-9");
        System.out.println("스텁 뒤: A-17/9000 → " + pg.charge("A-17", 9_000) + ", A-17/1 → " + pg.charge("A-17", 1));
        // 방금 일어난 목 호출은 pg.charge("A-17", 1) — when은 넘겨받은 문자열이 아니라 그 기록을 쓴다
        show("when(\"그냥 문자열\") — 직전에 목 호출이 있으면", () -> when("그냥 문자열").thenReturn("엉뚱한 스텁"));
        System.out.println("그 뒤 A-17/1 → " + pg.charge("A-17", 1));
        Thread t = new Thread(() -> show("when(\"그냥 문자열\") — 목 호출이 없던 새 스레드", () -> when("그냥 문자열").thenReturn("?")));
        t.start();
        try { t.join(); } catch (InterruptedException e) { throw new IllegalStateException(e); }

        System.out.println("\n⑧ 인자 매처");
        Notifier noti = mock();
        show("charge(\"C-1\", anyLong())", () -> when(pg.charge("C-1", anyLong())).thenReturn("TX-C"));
        show("charge(eq(\"C-1\"), anyLong())", () -> when(pg.charge(eq("C-1"), anyLong())).thenReturn("TX-C"));
        System.out.println("C-1/7 → " + pg.charge("C-1", 7));
        noti.send("kim", null);
        show("verify send(eq(\"kim\"), any())            ← null", () -> verify(noti).send(eq("kim"), any()));
        show("verify send(eq(\"kim\"), any(String.class)) ← null", () -> verify(noti).send(eq("kim"), any(String.class)));

        System.out.println("\n⑨ 스파이");
        RealGateway real = new RealGateway();
        RealGateway spy1 = spy(real);
        when(spy1.charge("D-1", 100)).thenReturn("FAKE");
        System.out.println("when(spy.charge)…    뒤 → " + spy1.charge("D-1", 100) + ", 진짜 결제 기록 " + spy1.log);
        RealGateway spy2 = spy(new RealGateway());
        doReturn("FAKE").when(spy2).charge("D-2", 100);
        System.out.println("doReturn().when(spy) 뒤 → " + spy2.charge("D-2", 100) + ", 진짜 결제 기록 " + spy2.log);

        System.out.println("\n⑩ final 클래스·레코드·static 메서드 (인라인 방식)");
        FinalCoupon coupon = mock(FinalCoupon.class);
        when(coupon.percent()).thenReturn(50);
        System.out.println("final 클래스 목: " + coupon.percent() + "%, 목의 클래스 = " + coupon.getClass().getSimpleName() + " (하위 클래스가 아님: " + (coupon.getClass() == FinalCoupon.class) + ")");
        Point p = mock(Point.class);
        when(p.x()).thenReturn(7);
        System.out.println("record 목: x=" + p.x());
        LocalDate fixed = LocalDate.of(2026, 10, 31);
        try (MockedStatic<LocalDate> st = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
            st.when(LocalDate::now).thenReturn(fixed);
            System.out.println("mockStatic 안: LocalDate.now() = " + LocalDate.now());
        }
        System.out.println("mockStatic 밖: 오늘로 돌아옴 = " + !LocalDate.now().equals(fixed));
        Notifier proxyLike = mock();
        System.out.println("인터페이스 목의 클래스 이름: " + proxyLike.getClass().getSimpleName().replaceAll("\\$\\w{6,}$", "\\$…"));

        System.out.println("\n⑪ verify 실패 메시지와 엄격한 스텁");
        Notifier n2 = mock();
        n2.send("kim", "[결제] A-17");
        show("verify(문구까지)", () -> verify(n2).send("kim", "A-17 결제 완료"));
        show("verify(never())", () -> verify(n2, never()).send(any(), any()));
        ArgumentCaptor<String> text = ArgumentCaptor.captor();
        verify(n2).send(eq("kim"), text.capture());
        System.out.println("ArgumentCaptor가 잡은 문구: " + text.getValue());
        show("안 쓴 스텁(STRICT_STUBS)", () -> {
            MockitoSession s = mockitoSession().strictness(org.mockito.quality.Strictness.STRICT_STUBS).startMocking();
            PaymentGateway g = mock();
            when(g.fee()).thenReturn(1);
            s.finishMocking();
        });
    }
}

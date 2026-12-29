import java.util.*;
import java.util.concurrent.*;

/** 잠들기 없이, 두 스레드의 순서를 직접 정해서 경쟁 상태를 언제나 드러내요. */
public class Interleave {
    // region code
    /** "읽고, 판단하고, 쓰기" 사이에 신호를 끼울 자리를 둔 대여 코드예요. */
    static class Rental {
        String state = "AVAILABLE";
        final List<String> approvals = Collections.synchronizedList(new ArrayList<>());
        final Runnable betweenReadAndWrite;                       // 평소에는 아무 일도 안 해요
        Rental(Runnable r) { betweenReadAndWrite = r; }

        String rent(String user) {
            if (!state.equals("AVAILABLE")) return "409";         // 읽고 판단
            betweenReadAndWrite.run();                            // ← 위험한 틈
            state = "HELD";                                       // 쓰기
            approvals.add(user);
            return "201";
        }
        synchronized String rentLocked(String user) { return rent(user); }
    }
    // endregion

    static void await(CyclicBarrier b, int ms) {
        try { b.await(ms, TimeUnit.MILLISECONDS); } catch (Exception e) { /* 혼자 기다리다 포기: 상대가 이 틈에 못 들어왔다는 뜻 */ }
    }

    static void both(String name, boolean locked) throws Exception {
        var meet = new CyclicBarrier(2);                          // 둘 다 틈에 도착해야 함께 떠나요
        var rental = new Rental(() -> await(meet, 300));
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> locked ? rental.rentLocked("U1") : rental.rent("U1"));
            var b = pool.submit(() -> locked ? rental.rentLocked("U2") : rental.rent("U2"));
            var codes = new ArrayList<>(List.of(a.get(), b.get())); Collections.sort(codes);
            System.out.println(name + " 응답 " + codes + ", 승인 " + rental.approvals.size() + "건");
        }
    }

    public static void main(String[] args) throws Exception {
        int twice = 0;
        for (int i = 0; i < 1_000; i++) {                          // 순서를 정하지 않고 그냥 동시에
            var rental = new Rental(() -> {});
            var start = new CountDownLatch(1);
            Thread x = Thread.ofPlatform().start(() -> { try { start.await(); } catch (InterruptedException e) {} rental.rent("U1"); });
            Thread y = Thread.ofPlatform().start(() -> { try { start.await(); } catch (InterruptedException e) {} rental.rent("U2"); });
            start.countDown(); x.join(); y.join();
            if (rental.approvals.size() == 2) twice++;
        }
        System.out.println("[1] 그냥 동시에 1,000번 돌리면    승인이 2건인 때 " + twice + "번");
        both("[2] 순서를 정하면, 잠금 없음 ", false);
        both("[3] 순서를 정하면, synchronized", true);
    }
}

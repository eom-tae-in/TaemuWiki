import java.lang.reflect.*;
import java.util.*;
import java.util.function.Consumer;

/** 어댑터, 데코레이터, 옵서버, 프록시를 알림과 승인으로 만나요. */
public class Patterns {
    interface Notifier { void send(String userId, String text); }

    // region adapter
    /** 바꿀 수 없는 외부 업체의 코드예요. 메서드 이름도 인자의 모양도 우리와 달라요. */
    static class VendorSms { int transmit(byte[] body, String phone) { System.out.println("      업체 전송 " + phone + " " + new String(body)); return 0; } }

    static class SmsAdapter implements Notifier {
        private final VendorSms vendor = new VendorSms();
        private final Map<String, String> phones = Map.of("U1", "010-0000-0001");
        public void send(String userId, String text) {
            if (vendor.transmit(text.getBytes(), phones.get(userId)) != 0) throw new IllegalStateException("전송 실패");
        }
    }
    // endregion

    // region decorator
    record Retry(Notifier inside, int times) implements Notifier {
        public void send(String userId, String text) {
            for (int i = 1; ; i++)
                try { inside.send(userId, text); return; }
                catch (RuntimeException e) { System.out.println("      " + i + "번째 실패"); if (i == times) throw e; }
        }
    }
    record Logged(Notifier inside) implements Notifier {
        public void send(String userId, String text) {
            System.out.println("      기록: " + userId + "에게 보내기 시작");
            inside.send(userId, text);
        }
    }
    // endregion

    // region observer
    static class Approvals {
        private final List<Consumer<String>> listeners = new ArrayList<>();
        void onApproved(Consumer<String> l) { listeners.add(l); }
        void approve(String bike) {
            System.out.println("      승인 저장 " + bike);
            for (var l : listeners) l.accept(bike);                // 누가 듣는지 몰라요
        }
    }
    // endregion

    // region proxy
    interface Service { void approve(String bike); void approveAll(List<String> bikes); }
    static class RealService implements Service {
        public void approve(String bike) { System.out.println("        " + bike + " 저장"); }
        public void approveAll(List<String> bikes) { for (String b : bikes) approve(b); }     // this.approve
    }
    /** approve가 불릴 때마다 트랜잭션을 여는 대리인이에요. */
    static Service transactional(Service real) {
        return (Service) Proxy.newProxyInstance(Service.class.getClassLoader(), new Class<?>[]{Service.class}, (p, method, args) -> {
            if (!method.getName().equals("approve")) return method.invoke(real, args);
            System.out.println("      시작");
            try { return method.invoke(real, args); } finally { System.out.println("      커밋"); }
        });
    }
    // endregion

    // region main
    public static void main(String[] args) {
        System.out.println("[1] 어댑터");
        new SmsAdapter().send("U1", "B17 확보");

        System.out.println("[2] 데코레이터. 감싸는 순서가 뜻을 바꿔요");
        int[] calls = {0};
        Notifier flaky = (u, t) -> { if (++calls[0] % 3 != 0) throw new IllegalStateException(); System.out.println("      전송 성공"); };
        System.out.println("    기록(재시도(알림))"); new Logged(new Retry(flaky, 3)).send("U1", "확보");
        System.out.println("    재시도(기록(알림))"); new Retry(new Logged(flaky), 3).send("U1", "확보");

        System.out.println("[3] 옵서버. 듣는 쪽이 실패하면");
        var approvals = new Approvals();
        approvals.onApproved(b -> { throw new IllegalStateException("통계 서버 응답 없음"); });
        approvals.onApproved(b -> System.out.println("      알림 " + b));
        try { approvals.approve("B17"); } catch (RuntimeException e) { System.out.println("      부른 쪽이 받은 오류: " + e.getMessage()); }

        System.out.println("[4] 프록시. 밖에서 부르면");
        Service s = transactional(new RealService());
        s.approve("B17");
        System.out.println("    안에서 자기 메서드를 부르면");
        s.approveAll(List.of("B17", "B18"));
    }
    // endregion
}

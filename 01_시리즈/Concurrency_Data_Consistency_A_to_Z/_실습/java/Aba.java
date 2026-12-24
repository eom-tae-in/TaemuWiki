import java.util.concurrent.atomic.*;

/** 값이 한 바퀴 돌아 제자리로 오면 CAS는 속아요. 늦은 요청이 새 대여를 뺏는지 봐요. */
public class Aba {
    enum Status { AVAILABLE, HELD }
    record Bike(Status status, int version) {}

    public static void main(String[] args) {
        // #region enumOnly
        var status = new AtomicReference<>(Status.AVAILABLE);
        Status seen = status.get();                  // 늦은 요청이 읽어 두고 멈춤
        status.set(Status.HELD);                     // 다른 사람이 빌림
        status.set(Status.AVAILABLE);                // 반납함
        boolean late = status.compareAndSet(seen, Status.HELD);
        // #endregion
        System.out.println("상태만 비교: 늦은 요청 " + (late ? "성공" : "거절"));

        // #region together
        var bike = new AtomicReference<>(new Bike(Status.AVAILABLE, 7));
        Bike old = bike.get();
        bike.set(new Bike(Status.HELD, 8));
        bike.set(new Bike(Status.AVAILABLE, 9));
        boolean lateBike = bike.compareAndSet(old,
                new Bike(Status.HELD, old.version() + 1));
        // #endregion
        System.out.println("상태와 번호를 한 객체로: 늦은 요청 " + (lateBike ? "성공" : "거절") + ", 지금 " + bike.get());

        // #region identity
        var same = new AtomicReference<>(new Bike(Status.AVAILABLE, 7));
        boolean byValue = same.compareAndSet(new Bike(Status.AVAILABLE, 7), new Bike(Status.HELD, 8));
        // #endregion
        System.out.println("내용은 같지만 새로 만든 객체로 비교: " + (byValue ? "성공" : "거절"));

        var small = new AtomicReference<Integer>(127);
        var big = new AtomicReference<Integer>(128);
        System.out.println("Integer 127로 비교: " + small.compareAndSet(127, 0) + ", 128로 비교: " + big.compareAndSet(128, 0));
        if (!late || lateBike || byValue) throw new AssertionError();
    }
}

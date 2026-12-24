import java.util.concurrent.*;

/** 락은 메서드가 아니라 객체에 걸려요. 어떤 객체에 거느냐에 따라 성공자가 달라져요. */
public class TwoServices {
    static class Bike { boolean free = true; }

    // #region service
    static class BikeService {
        private final CyclicBarrier gate;          // 기록
        BikeService(CyclicBarrier gate) { this.gate = gate; }   // 기록

        synchronized boolean takeWithThis(Bike bike) {      // 이 서비스 객체를 잠가요
            return checkAndTake(bike);
        }
        boolean takeWithBike(Bike bike) {
            synchronized (bike) { return checkAndTake(bike); }   // 자전거를 잠가요
        }
        static synchronized boolean takeWithClass(Bike bike, CyclicBarrier gate) {
            return checkAndTake(bike, gate);                // 클래스 하나를 잠가요
        }
        // #endregion
        boolean checkAndTake(Bike bike) { return checkAndTake(bike, gate); }
        /** 읽은 다음 상대가 오는지 0.2초 기다려 봐요. 둘이 함께 들어왔다면 여기서 만나요. */
        static boolean checkAndTake(Bike bike, CyclicBarrier gate) {
            boolean free = bike.free;
            try { gate.await(200, TimeUnit.MILLISECONDS); } catch (Exception alone) { /* 혼자 들어왔어요 */ }
            if (free) bike.free = false;
            return free;
        }
    }

    interface Take { boolean run(BikeService service, Bike bike, CyclicBarrier gate); }

    static int winners(boolean twoServices, Take take) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var bike = new Bike();
            var gate = new CyclicBarrier(2);
            var s1 = new BikeService(gate);
            var s2 = twoServices ? new BikeService(gate) : s1;
            var a = pool.submit(() -> take.run(s1, bike, gate));
            var b = pool.submit(() -> take.run(s2, bike, gate));
            return (a.get(3, TimeUnit.SECONDS) ? 1 : 0) + (b.get(3, TimeUnit.SECONDS) ? 1 : 0);
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("서비스 객체 하나, this를 잠금:   " + winners(false, (s, b, g) -> s.takeWithThis(b)) + "명 성공");
        System.out.println("서비스 객체 둘, this를 잠금:     " + winners(true, (s, b, g) -> s.takeWithThis(b)) + "명 성공");
        System.out.println("서비스 객체 둘, 자전거를 잠금:   " + winners(true, (s, b, g) -> s.takeWithBike(b)) + "명 성공");
        System.out.println("서비스 객체 둘, 클래스를 잠금:   " + winners(true, (s, b, g) -> BikeService.takeWithClass(b, g)) + "명 성공");
        System.out.println("한쪽은 this, 한쪽은 자전거:      " + mixed() + "명 성공");
    }
    static int mixed() throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var bike = new Bike(); var gate = new CyclicBarrier(2); var s = new BikeService(gate);
            var a = pool.submit(() -> s.takeWithThis(bike)); var b = pool.submit(() -> s.takeWithBike(bike));
            return (a.get() ? 1 : 0) + (b.get() ? 1 : 0);
        }
    }
}

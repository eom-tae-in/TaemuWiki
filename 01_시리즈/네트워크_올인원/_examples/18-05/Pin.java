import java.util.concurrent.*;

/** 가상 스레드 200개가 저마다 자기 자물쇠를 쥐고 0.1초 자요.  Pin.java */
class Pin {
    public static void main(String[] args) throws Exception {
        long t = System.nanoTime();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 200; i++) { var lock = new Object(); ex.submit(() -> { synchronized (lock) { Thread.sleep(100); } return null; }); }
        }
        System.out.printf("JDK %s, CPU %d개: %,dms%n", Runtime.version().feature(), Runtime.getRuntime().availableProcessors(), (System.nanoTime() - t) / 1_000_000);
    }
}

import java.awt.EventQueue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** 26-07 퀴즈 2: 출력 예측 — 이벤트 큐의 순서, EDT 판별, Swing Timer가 도는 스레드. */
public class Quiz {
    public static void main(String[] args) throws Exception {
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        EventQueue.invokeAndWait(() -> {
            log.add("A");
            EventQueue.invokeLater(() -> log.add("C"));
            log.add("B");
        });
        EventQueue.invokeAndWait(() -> log.add("D"));
        System.out.println(log);

        boolean[] inside = new boolean[1];
        EventQueue.invokeAndWait(() -> inside[0] = SwingUtilities.isEventDispatchThread());
        System.out.println(SwingUtilities.isEventDispatchThread() + " " + inside[0]);

        CountDownLatch done = new CountDownLatch(1);
        int[] ticks = new int[1];
        boolean[] allOnEdt = {true};
        Timer timer = new Timer(10, null);
        timer.addActionListener(e -> {
            allOnEdt[0] &= SwingUtilities.isEventDispatchThread();
            if (++ticks[0] == 3) {
                timer.stop();
                done.countDown();
            }
        });
        timer.start();
        done.await();
        System.out.println(allOnEdt[0] + " " + ticks[0]);
        System.exit(0);
    }
}

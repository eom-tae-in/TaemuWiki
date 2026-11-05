import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.HeadlessException;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.plaf.nimbus.NimbusLookAndFeel;

/**
 * 26-07 데스크톱 GUI — 화면이 없는(headless) 환경에서 ① 무엇이 되고 안 되나, ② Swing 화면을 이미지로 그리기(Metal·Nimbus),
 * ③ 이벤트 디스패치 스레드(EDT)를 막으면 / SwingWorker로 빼면, ④ EDT 규칙 위반 잡기. 파일은 work/에만 두고 지워요.
 * KEEP_PNG=경로 를 주면 그린 그림을 그 경로에 복사해 둬요.
 */
public class GuiLab {
    static final Path W = Path.of("work");

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            environment();
            render();
            edt();
            violations();
        } finally {
            clean();
        }
    }

    // ---------- ① 환경 ----------

    static void environment() {
        System.out.println("① 화면 없는 환경(headless)에서");
        System.out.println("  headless? " + GraphicsEnvironment.isHeadless() + " | 툴킷 " + Toolkit.getDefaultToolkit().getClass().getSimpleName());
        try {
            new JFrame("창");
            System.out.println("  JFrame 만들기 → 성공");
        } catch (HeadlessException e) {
            System.out.println("  JFrame 만들기 → HeadlessException(창·대화상자 같은 '진짜 창'은 화면이 있어야 해요)");
        }
        Module desktop = ModuleLayer.boot().findModule("java.desktop").orElseThrow();
        long awt = desktop.getPackages().stream().filter(p -> p.startsWith("java.awt")).count();
        long swing = desktop.getPackages().stream().filter(p -> p.startsWith("javax.swing")).count();
        System.out.println("  java.desktop 모듈: 패키지 " + desktop.getPackages().size() + "개(java.awt.* " + awt + "개, javax.swing.* " + swing + "개) | JavaFX 모듈? "
                + ModuleLayer.boot().findModule("javafx.graphics").isPresent());
        String[] fonts = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        long korean = Arrays.stream(fonts).filter(f -> new Font(f, Font.PLAIN, 12).canDisplayUpTo("주문 확인") == -1).count();
        System.out.println("  글꼴 " + fonts.length + "종 중 한글을 그릴 수 있는 글꼴 " + korean + "종 | 논리 글꼴 Dialog가 한글을 그리나? "
                + (new Font(Font.DIALOG, Font.PLAIN, 12).canDisplayUpTo("주문 확인") == -1));
        System.out.println();
    }

    // ---------- ② 그리기: 창 없이 Swing 컴포넌트를 이미지에 그려요(가벼운 컴포넌트라 가능) ----------

    static JComponent orderScreen(String lafName) {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JLabel title = new JLabel("주문 확인 — " + lafName);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        root.add(title, BorderLayout.NORTH);
        JTable table = new JTable(new Object[][] {{"키보드", 2, "64,000"}, {"마우스", 1, "21,000"}, {"모니터", 1, "289,000"}},
                new Object[] {"상품", "수량", "금액(원)"});
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());   // 보통은 화면에 붙을 때(addNotify) 자동으로 해 줘요
        scroll.setPreferredSize(new java.awt.Dimension(300, 90));
        root.add(scroll, BorderLayout.CENTER);
        JPanel side = new JPanel(new GridLayout(4, 1, 4, 4));
        side.add(new JTextField("쿠폰 코드"));
        JCheckBox gift = new JCheckBox("선물 포장", true);
        side.add(gift);
        JProgressBar bar = new JProgressBar(0, 100);
        bar.setValue(60);
        bar.setStringPainted(true);
        side.add(bar);
        side.add(new JButton("결제하기"));
        root.add(side, BorderLayout.EAST);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        south.add(new JLabel("합계 374,000원"));
        root.add(south, BorderLayout.SOUTH);
        return root;
    }

    static void render() throws Exception {
        System.out.println("② 창 없이 Swing 화면을 이미지로 그리기 — 같은 코드, 룩앤필(L&F)만 바꿔서");
        int w = 520, h = 230;
        BufferedImage img = new BufferedImage(w, h * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        List<String> report = new ArrayList<>();
        LookAndFeel[] lafs = {new MetalLookAndFeel(), new NimbusLookAndFeel()};
        for (int i = 0; i < lafs.length; i++) {
            UIManager.setLookAndFeel(lafs[i]);
            JComponent screen = orderScreen(lafs[i].getName());
            screen.setSize(w, h);
            layout(screen);
            Graphics2D part = (Graphics2D) g.create(0, i * h, w, h);
            screen.printAll(part);                          // 화면 대신 이미지에 그려요
            part.dispose();
            report.add(lafs[i].getName() + " 컴포넌트 " + count(screen) + "개");
        }
        g.dispose();
        Path png = W.resolve("order.png");
        ImageIO.write(img, "png", png.toFile());
        long nonWhite = 0;
        for (int y = 0; y < img.getHeight(); y += 2) for (int x = 0; x < img.getWidth(); x += 2) if ((img.getRGB(x, y) & 0xFFFFFF) != 0xFFFFFF) nonWhite++;
        System.out.println("  " + report + " | 그림 " + img.getWidth() + "×" + img.getHeight() + " PNG " + Files.size(png) / 1024 + "KB | 흰색이 아닌 표본 점 " + nonWhite + "개");
        String keep = System.getenv("KEEP_PNG");
        if (keep != null) {
            Files.copy(png, Path.of(keep), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            System.out.println("  그림을 " + keep + "에 복사했어요");
        }
        UIManager.setLookAndFeel(new MetalLookAndFeel());
        System.out.println();
    }

    static void layout(Component c) {
        if (c instanceof Container k) {
            k.doLayout();
            for (Component child : k.getComponents()) layout(child);
        }
    }

    static int count(Component c) {
        int n = 1;
        if (c instanceof Container k) for (Component child : k.getComponents()) n += count(child);
        return n;
    }

    // ---------- ③ EDT: 화면 갱신과 이벤트는 모두 스레드 하나(EDT)가 처리해요 ----------

    static void edt() throws Exception {
        System.out.println("③ 이벤트 디스패치 스레드(EDT) — 50ms 뒤에 들어온 '클릭' 이벤트가 처리되기까지");
        // (가) 버튼 처리기 안에서 500ms짜리 일을 바로 하면
        long[] clickAt = new long[1];
        long t0 = System.nanoTime();
        EventQueue.invokeLater(() -> sleep(500));                       // 오래 걸리는 일을 EDT에서
        sleep(50);
        long posted = System.nanoTime();
        CountDownLatch done = new CountDownLatch(1);
        EventQueue.invokeLater(() -> { clickAt[0] = System.nanoTime(); done.countDown(); });
        done.await();
        System.out.printf("  EDT에서 500ms 작업 → 클릭 처리까지 %d ms 기다림(그동안 화면도 멈춰요)%n", (clickAt[0] - posted) / 1_000_000);

        // (나) SwingWorker로 일을 다른 스레드에 보내면
        List<String> where = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch finished = new CountDownLatch(1);
        SwingWorker<Integer, Integer> worker = new SwingWorker<>() {
            @Override protected Integer doInBackground() {
                where.add("doInBackground:" + (SwingUtilities.isEventDispatchThread() ? "EDT" : Thread.currentThread().getName().replaceAll("-\\d+$", "")));
                for (int p = 20; p <= 100; p += 20) { sleep(100); publish(p); }
                return 42;
            }
            @Override protected void process(List<Integer> chunks) { where.add("process" + chunks + ":" + (SwingUtilities.isEventDispatchThread() ? "EDT" : "다른 스레드")); }
            @Override protected void done() { where.add("done:" + (SwingUtilities.isEventDispatchThread() ? "EDT" : "다른 스레드")); finished.countDown(); }
        };
        EventQueue.invokeAndWait(worker::execute);
        sleep(50);
        long posted2 = System.nanoTime();
        CountDownLatch done2 = new CountDownLatch(1);
        long[] clickAt2 = new long[1];
        EventQueue.invokeLater(() -> { clickAt2[0] = System.nanoTime(); done2.countDown(); });
        done2.await();
        finished.await();
        System.out.printf("  SwingWorker로 500ms 작업 → 클릭 처리까지 %d ms | 결과 %d%n", (clickAt2[0] - posted2) / 1_000_000, worker.get());
        System.out.println("  어느 스레드에서 불렸나: " + summarize(where));
        System.out.println("  (EDT 이름: " + edtName() + ", 전체 걸린 시간 " + (System.nanoTime() - t0) / 1_000_000 + " ms)");
        System.out.println();
    }

    /** process는 묶여서 오는 횟수가 실행마다 달라서, 첫·끝만 보여 줘요. */
    static String summarize(List<String> where) {
        List<String> p = where.stream().filter(s -> s.startsWith("process")).toList();
        List<String> others = where.stream().filter(s -> !s.startsWith("process")).toList();
        boolean allEdt = p.stream().allMatch(s -> s.endsWith(":EDT"));
        return others.get(0) + " | process " + p.size() + "번(" + (allEdt ? "모두 EDT" : "EDT 아님 섞임") + ", 받은 진행률 합계 "
                + p.stream().flatMap(s -> Arrays.stream(s.replaceAll(".*\\[(.*)\\].*", "$1").split(", "))).mapToInt(Integer::parseInt).sum() + ") | " + others.get(1);
    }

    static String edtName() throws Exception {
        String[] n = new String[1];
        EventQueue.invokeAndWait(() -> n[0] = Thread.currentThread().getName());
        return n[0];
    }

    // ---------- ④ EDT 규칙 위반 잡기 ----------

    static final class CheckingRepaintManager extends RepaintManager {
        final List<String> violations = Collections.synchronizedList(new ArrayList<>());
        @Override public void addDirtyRegion(JComponent c, int x, int y, int w, int h) {
            if (!SwingUtilities.isEventDispatchThread()) violations.add(c.getClass().getSimpleName() + " on " + Thread.currentThread().getName());
            super.addDirtyRegion(c, x, y, w, h);
        }
    }

    static void violations() throws Exception {
        System.out.println("④ 규칙: Swing 컴포넌트는 EDT에서만 만지기 — 위반을 RepaintManager로 잡아요");
        CheckingRepaintManager rm = new CheckingRepaintManager();
        JLabel[] label = new JLabel[1];
        EventQueue.invokeAndWait(() -> {
            RepaintManager.setCurrentManager(rm);
            label[0] = new JLabel("대기");
            label[0].setSize(100, 20);
        });
        label[0].setText("main에서 바꿈");                                          // 위반
        EventQueue.invokeAndWait(() -> label[0].setText("EDT에서 바꿈"));            // 올바름
        Thread worker = Thread.ofPlatform().name("worker").start(() -> label[0].setText("worker에서 바꿈"));   // 위반
        worker.join();
        System.out.println("  잡힌 위반 " + rm.violations.size() + "건 " + rm.violations);
        String err;
        try {
            EventQueue.invokeAndWait(() -> {
                try {
                    EventQueue.invokeAndWait(() -> { });
                } catch (Error e) {
                    throw e;
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            err = "없음";
        } catch (java.lang.reflect.InvocationTargetException e) {
            err = e.getCause().getClass().getSimpleName() + ": " + e.getCause().getMessage();
        }
        System.out.println("  EDT 안에서 invokeAndWait → " + err);
    }

    static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

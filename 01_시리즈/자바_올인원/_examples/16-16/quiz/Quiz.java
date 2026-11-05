import java.lang.ref.WeakReference;

public class Quiz {
    static final class Node {
        Node left, right;
        final byte[] data = new byte[1 << 20];
    }

    static Node root;

    static String gone(WeakReference<?>... refs) throws InterruptedException {
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(30); }
        StringBuilder sb = new StringBuilder();
        for (WeakReference<?> r : refs) sb.append(r.get() == null ? "X" : "O");
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        Node a = new Node(), b = new Node(), c = new Node(), d = new Node();
        root = a;
        a.left = b; a.right = c;
        b.left = d; c.left = d;
        WeakReference<Node> wb = new WeakReference<>(b), wc = new WeakReference<>(c), wd = new WeakReference<>(d);
        a = b = c = d = null;

        String first = gone(wb, wc, wd);
        root.left = null;
        String second = gone(wb, wc, wd);
        root.right = null;
        String third = gone(wb, wc, wd);
        System.out.println(first + " " + second + " " + third);
    }
}

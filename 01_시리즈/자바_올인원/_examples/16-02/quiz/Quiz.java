import java.lang.ref.WeakReference;

public class Quiz {
    static final class Node { Node next; }
    static Node root;

    static boolean gone(WeakReference<?> w) throws InterruptedException { System.gc(); Thread.sleep(50); return w.get() == null; }

    public static void main(String[] args) throws Exception {
        Node a = new Node(), b = new Node();
        a.next = b; b.next = a;                    // a ⇄ b 순환
        Node c = new Node(), d = new Node();
        c.next = d; root = c;                       // root → c → d
        WeakReference<Node> wa = new WeakReference<>(a), wc = new WeakReference<>(c), wd = new WeakReference<>(d);
        a = b = c = d = null;
        System.out.print(gone(wa) + " " + gone(wc) + " " + gone(wd) + " ");
        root.next = null;
        System.out.print(gone(wd) + " ");
        root = null;
        System.out.println(gone(wc));
    }
}

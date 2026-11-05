import java.lang.ref.WeakReference;

public class Quiz {
    static Object keep;

    public static void main(String[] args) throws Exception {
        Object a = new Object(), b = new Object();
        WeakReference<Object> wa = new WeakReference<>(a), wb = new WeakReference<>(b);   // GC를 막지 않는 '관찰용' 참조
        keep = b;
        a = null;
        b = null;
        System.gc();
        Thread.sleep(100);
        System.out.println((wa.get() == null) + " " + (wb.get() == null) + " " + (wb.get() == keep));
    }
}

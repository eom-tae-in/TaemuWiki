package demo;

import java.util.logging.*;

// JUL의 LogManager는 로거를 약한 참조로 들고 있음 → 참조를 안 잡아 두면 설정이 GC와 함께 사라짐
public class WeakDemo {
    static final Logger KEPT = Logger.getLogger("com.shop.kept");          // 필드로 잡아 둠

    public static void main(String[] a) throws Exception {
        KEPT.setLevel(Level.FINEST);
        Logger.getLogger("com.shop.pay").setLevel(Level.FINEST);           // 참조를 버림
        System.out.println("직후:  pay=" + Logger.getLogger("com.shop.pay").getLevel() + ", kept=" + Logger.getLogger("com.shop.kept").getLevel());
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(50); }
        System.out.println("GC 뒤: pay=" + Logger.getLogger("com.shop.pay").getLevel() + ", kept=" + Logger.getLogger("com.shop.kept").getLevel());
    }
}

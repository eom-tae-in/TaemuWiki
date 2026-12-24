package demo;

import org.slf4j.*;

// 설정한 로거를 잡아 두지 않고 GC하면? (JUL은 레벨을 잃었음 — ../src/demo/WeakDemo.java)
public class Gc {
    public static void main(String[] a) throws Exception {
        ((ch.qos.logback.classic.Logger) LoggerFactory.getLogger("com.shop.pay")).setLevel(ch.qos.logback.classic.Level.TRACE);
        int id = System.identityHashCode(LoggerFactory.getLogger("com.shop.pay"));
        for (int i = 0; i < 5; i++) { System.gc(); Thread.sleep(50); }
        var again = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger("com.shop.pay");
        System.out.println("GC 뒤 Logback 로거: 레벨 " + again.getLevel() + ", 같은 객체 " + (id == System.identityHashCode(again)));
    }
}

package demo;

import java.util.logging.*;

// JUL: 이름으로 만든 나무 구조, 로거 레벨과 핸들러 레벨
public class JulDemo {
    public static void main(String[] a) {
        Logger shop = Logger.getLogger("com.shop");
        Logger order = Logger.getLogger("com.shop.order");
        System.err.println("부모: com.shop.order → " + order.getParent().getName() + " → \"" + shop.getParent().getName() + "\"(루트)");
        System.err.println("레벨: order=" + order.getLevel() + ", 루트=" + Logger.getLogger("").getLevel()
                + ", 루트 핸들러=" + Logger.getLogger("").getHandlers()[0].getClass().getSimpleName() + "/" + Logger.getLogger("").getHandlers()[0].getLevel());
        order.info("① info — 루트 INFO를 물려받아 보임");
        order.fine("② fine — 안 보임");
        shop.setLevel(Level.FINE);
        order.fine("③ fine — com.shop을 FINE으로 낮췄지만 루트의 ConsoleHandler가 INFO라 안 보임");
        ConsoleHandler h = new ConsoleHandler();
        h.setLevel(Level.ALL);
        shop.addHandler(h);
        order.fine("④ fine — com.shop에 ALL 핸들러를 붙이자 보임 (한 번)");
        order.info("⑤ info — com.shop 핸들러 + 루트 핸들러, 두 번 찍힘");
        shop.setUseParentHandlers(false);
        order.info("⑥ info — setUseParentHandlers(false)로 한 번만");
    }
}

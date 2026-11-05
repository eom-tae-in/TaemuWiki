package shop;

import java.io.IOException;
import java.lang.reflect.Proxy;
import javax.sql.DataSource;
import mini.Annotations.Component;
import mini.CommandLineRunner;
import mini.Container;
import mini.autoconfig.SimpleCache;

@Component
public class Runner implements CommandLineRunner {
    private final OrderService orders;
    private final OrderRepository repository;
    private final PriceConfig price;
    private final Notifier notifier;

    public Runner(OrderService orders, OrderRepository repository, PriceConfig price, Notifier notifier) {
        this.orders = orders;
        this.repository = repository;
        this.price = price;
        this.notifier = notifier;
    }

    @Override
    public void run(Container c) {
        System.out.println("[runner] 주입된 OrderService: 프록시? " + Proxy.isProxyClass(orders.getClass()) + " (" + orders.getClass().getName() + ")");
        System.out.println("[runner] " + price + " → place(kim, 2) = " + orders.place("kim", 2));
        try { orders.place("lee", 0); } catch (IllegalArgumentException e) { System.out.println("[runner] place(lee, 0) → " + e.getClass().getSimpleName()); }
        try { orders.importAll(" "); } catch (IOException e) { System.out.println("[runner] importAll(\" \") → " + e.getClass().getSimpleName()); }
        System.out.println("[runner] 트랜잭션 로그 " + c.txLog);
        orders.audit("밖에서 직접");
        System.out.println("[runner] 밖에서 audit 호출 뒤 로그 끝 두 줄 " + c.txLog.subList(c.txLog.size() - 2, c.txLog.size()));
        System.out.println("[runner] 저장 " + repository.count() + "건 · Notifier 후보 2개 중 주입된 것 " + notifier.getClass().getSimpleName());
        System.out.println("[runner] 프로토타입 두 번 같은 객체? " + (c.getBean(RequestTicket.class) == c.getBean(RequestTicket.class))
                + " | 싱글톤 두 번 같은 객체? " + (c.getBean(OrderService.class) == c.getBean(OrderService.class)));
        try { c.getBean(DefaultOrderService.class); } catch (ClassCastException e) { System.out.println("[runner] getBean(DefaultOrderService.class) → ClassCastException"); }
        System.out.println("[runner] DataSource = " + c.getBean(DataSource.class) + " | 캐시 빈 있음? " + c.has(SimpleCache.class));
    }
}

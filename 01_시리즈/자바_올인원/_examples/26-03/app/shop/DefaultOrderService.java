package shop;

import java.io.IOException;
import mini.Annotations.Component;
import mini.Annotations.Transactional;

@Component
public class DefaultOrderService implements OrderService {
    private final OrderRepository repository;
    private final Notifier notifier;
    private final PriceConfig price;

    public DefaultOrderService(OrderRepository repository, Notifier notifier, PriceConfig price) {
        this.repository = repository;
        this.notifier = notifier;
        this.price = price;
    }

    @Override
    @Transactional
    public int place(String who, int qty) {
        if (qty <= 0) throw new IllegalArgumentException("수량은 1 이상이어야 해요");
        int total = price.total(qty);
        repository.save(who, total);
        this.audit(who + " 주문 " + total);   // 자기 자신 호출: 프록시를 거치지 않아요
        notifier.send(who);
        return total;
    }

    @Override
    @Transactional
    public void audit(String message) { }

    @Override
    @Transactional
    public int importAll(String csv) throws IOException {
        if (csv.isBlank()) throw new IOException("빈 파일");
        return csv.split(",").length;
    }
}

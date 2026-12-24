package cafe.order;

import cafe.common.NotFoundException;
import cafe.discount.DiscountPolicy;
import cafe.member.Member;
import cafe.member.MemberRepository;
import cafe.menu.MenuService;
import cafe.stock.StockService;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrderService {
    private final MemberRepository memberRepository;
    private final MenuService menuService;
    private final OrderRepository orderRepository;
    private final StockService stockService;
    private final DiscountPolicy discountPolicy;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public OrderService(MemberRepository memberRepository, MenuService menuService, OrderRepository orderRepository,
                        StockService stockService, DiscountPolicy discountPolicy, Clock clock,
                        ApplicationEventPublisher events) {
        this.memberRepository = memberRepository;
        this.menuService = menuService;
        this.orderRepository = orderRepository;
        this.stockService = stockService;
        this.discountPolicy = discountPolicy;
        this.clock = clock;
        this.events = events;
    }

    @Transactional
    public OrderView createOrder(Long memberId, List<Item> items) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NotFoundException("회원 없음: " + memberId));
        List<OrderLine> lines = items.stream().map(this::line).toList();
        Order order = orderRepository.save(Order.place(member, lines, discountPolicy, clock.instant()));
        events.publishEvent(OrderEvent.of(OrderEvent.Type.PLACED, order, order.orderedAt()));
        takeStock(lines);                                        // 인기 메뉴의 줄은 여기서 생겨요. 잠근 뒤에는 커밋만 남게 맨 끝에
        return OrderView.from(order);
    }

    private OrderLine line(Item item) {
        return new OrderLine(menuService.menu(item.menuId()), item.quantity());
    }

    private void takeStock(List<OrderLine> lines) {
        lines.stream().sorted(Comparator.comparing(OrderLine::menuId))   // 모두 같은 순서로 잠가요
                .forEach(line -> stockService.take(line.menuId(), line.menuName(), line.quantity()));
    }

    @Transactional
    public OrderView cancel(Long memberId, Long id) {
        return cancel(find(memberId, id), "손님이 취소했어요");
    }

    /** 결제 서비스가 돈을 받았대요. */
    @Transactional
    public void paid(Long id) {
        Order order = find(id);
        if (order.pay()) {
            events.publishEvent(OrderEvent.of(OrderEvent.Type.PAID, order, clock.instant()));
        }
    }

    /** 결제가 거절됐거나 끝내 답이 없어요. 잡아 둔 재고를 돌려놔요. */
    @Transactional
    public void unpaid(Long id, String reason) {
        Order order = find(id);
        if (order.status() == OrderStatus.ORDERED) {
            cancel(order, reason);
        }
    }

    private OrderView cancel(Order order, String reason) {
        order.cancel(reason);
        order.lines().stream().sorted(Comparator.comparing(OrderLine::menuId))
                .forEach(line -> stockService.putBack(line.menuId(), line.quantity()));
        events.publishEvent(OrderEvent.of(OrderEvent.Type.CANCELED, order, clock.instant()));
        return OrderView.from(order);
    }

    public OrderView order(Long memberId, Long id) {
        return OrderView.from(find(memberId, id));
    }

    public Slice<OrderView> orders(Long memberId, Pageable pageable) {
        return orderRepository.findByMemberIdOrderByIdDesc(memberId, pageable).map(OrderView::from);
    }

    @PreAuthorize("hasRole('OWNER')")
    public Slice<OrderView> allOrders(Pageable pageable) {
        return orderRepository.findAllByOrderByIdDesc(pageable).map(OrderView::from);
    }

    /** 남의 주문은 "권한 없음"이 아니라 "없음"이에요. 번호가 있는지도 알려 주지 않아요. */
    private Order find(Long memberId, Long id) {
        return orderRepository.findByIdAndMemberId(id, memberId).orElseThrow(() -> new NotFoundException("주문 없음: " + id));
    }

    private Order find(Long id) {
        return orderRepository.findById(id).orElseThrow(() -> new NotFoundException("주문 없음: " + id));
    }

    public record Item(Long menuId, int quantity) {
    }
}

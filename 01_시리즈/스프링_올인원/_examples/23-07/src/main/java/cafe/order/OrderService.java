package cafe.order;

import cafe.common.NotFoundException;
import cafe.discount.DiscountPolicy;
import cafe.member.Member;
import cafe.member.MemberRepository;
import cafe.menu.Menu;
import cafe.menu.MenuRepository;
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
    private final MenuRepository menuRepository;
    private final OrderRepository orderRepository;
    private final StockService stockService;
    private final DiscountPolicy discountPolicy;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public OrderService(MemberRepository memberRepository, MenuRepository menuRepository, OrderRepository orderRepository,
                        StockService stockService, DiscountPolicy discountPolicy, Clock clock,
                        ApplicationEventPublisher events) {
        this.memberRepository = memberRepository;
        this.menuRepository = menuRepository;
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
        Menu menu = menuRepository.findById(item.menuId())
                .orElseThrow(() -> new NotFoundException("메뉴 없음: " + item.menuId()));
        return new OrderLine(menu, item.quantity());
    }

    private void takeStock(List<OrderLine> lines) {
        lines.stream().sorted(Comparator.comparing(OrderLine::menuId))   // 모두 같은 순서로 잠가요
                .forEach(line -> stockService.take(line.menuId(), line.menuName(), line.quantity()));
    }

    @Transactional
    public OrderView cancel(Long memberId, Long id) {
        Order order = find(memberId, id);
        order.cancel();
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

    public record Item(Long menuId, int quantity) {
    }
}

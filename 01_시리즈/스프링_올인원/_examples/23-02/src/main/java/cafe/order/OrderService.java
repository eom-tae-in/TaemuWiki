package cafe.order;

import cafe.common.NotFoundException;
import cafe.discount.DiscountPolicy;
import cafe.member.Member;
import cafe.member.MemberRepository;
import cafe.menu.Menu;
import cafe.menu.MenuRepository;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
    private final MemberRepository memberRepository;
    private final MenuRepository menuRepository;
    private final OrderRepository orderRepository;
    private final DiscountPolicy discountPolicy;

    public OrderService(MemberRepository memberRepository, MenuRepository menuRepository,
                        OrderRepository orderRepository, DiscountPolicy discountPolicy) {
        this.memberRepository = memberRepository;
        this.menuRepository = menuRepository;
        this.orderRepository = orderRepository;
        this.discountPolicy = discountPolicy;
    }

    public Order createOrder(String memberName, String menuName) {
        Member member = memberRepository.findByName(memberName)
                .orElseThrow(() -> new NotFoundException("회원 없음: " + memberName));
        Menu menu = menuRepository.findByName(menuName)
                .orElseThrow(() -> new NotFoundException("메뉴 없음: " + menuName));
        int discount = discountPolicy.discount(member, menu.price());
        return orderRepository.save(new Order(null, member.name(), menu.name(), menu.price(), discount));
    }

    public Order order(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("주문 없음: " + id));
    }
}

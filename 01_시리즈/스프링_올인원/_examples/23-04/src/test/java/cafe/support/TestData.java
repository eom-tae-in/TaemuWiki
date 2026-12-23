package cafe.support;

import cafe.member.Grade;
import cafe.member.Member;
import cafe.member.MemberRepository;
import cafe.menu.MenuService;
import cafe.menu.MenuView;
import cafe.stock.StockRepository;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.test.context.TestComponent;

/** 테스트마다 새 회원과 새 메뉴를 만들어요. 그래서 DB를 비우지 않아도 서로 섞이지 않아요. */
@TestComponent
public class TestData {
    private static final AtomicInteger sequence = new AtomicInteger();
    private final MemberRepository members;
    private final MenuService menus;
    private final StockRepository stocks;

    public TestData(MemberRepository members, MenuService menus, StockRepository stocks) {
        this.members = members;
        this.menus = menus;
        this.stocks = stocks;
    }

    public Member member(Grade grade) {
        return members.save(new Member("손님" + sequence.incrementAndGet(), grade));
    }

    public MenuView menu(int price, int stock) {
        return menus.register("메뉴" + sequence.incrementAndGet(), price, stock);
    }

    public int stockOf(MenuView menu) {
        return stocks.findById(menu.id()).orElseThrow().quantity();
    }
}

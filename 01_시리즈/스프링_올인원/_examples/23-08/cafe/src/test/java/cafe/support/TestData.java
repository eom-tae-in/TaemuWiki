package cafe.support;

import cafe.auth.TokenIssuer;
import cafe.member.Grade;
import cafe.member.Member;
import cafe.member.MemberRepository;
import cafe.member.MemberService;
import cafe.menu.MenuView;
import cafe.menu.store.Menu;
import cafe.menu.store.MenuRepository;
import cafe.stock.store.Stock;
import cafe.stock.store.StockRepository;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 테스트마다 새 회원과 새 메뉴를 만들어요. 그래서 DB를 비우지 않아도 서로 섞이지 않아요. */
@TestComponent
public class TestData {
    private static final AtomicInteger sequence = new AtomicInteger();
    private final MemberRepository members;
    private final MemberService memberService;
    private final MenuRepository menus;
    private final StockRepository stocks;
    private final TokenIssuer tokens;
    private final JdbcClient jdbc;

    public TestData(MemberRepository members, MemberService memberService, MenuRepository menus, StockRepository stocks,
                    TokenIssuer tokens, JdbcClient jdbc) {
        this.members = members;
        this.memberService = memberService;
        this.menus = menus;
        this.stocks = stocks;
        this.tokens = tokens;
        this.jdbc = jdbc;
    }

    public Member member(Grade grade) {
        return members.save(new Member("손님", grade));
    }

    /** 점주는 가입으로 만들 수 없으니 운영에서처럼 SQL로 바꿔요. */
    public Member owner() {
        Member member = member(Grade.BASIC);
        jdbc.sql("update member set role = 'OWNER' where id = ?").param(member.id()).update();
        return member;
    }

    /** 로그인 과정을 건너뛰고 출입증만 바로 만들어요. */
    public String bearer(Member member) {
        return "Bearer " + tokens.issue(memberService.member(member.id())).accessToken();
    }

    public MenuView menu(int price, int stock) {
        Menu menu = menus.save(new Menu(name("메뉴"), price));
        stocks.save(new Stock(menu.id(), stock));
        return new MenuView(menu.id(), menu.name(), menu.price());
    }

    public int stockOf(MenuView menu) {
        return stocks.findById(menu.id()).orElseThrow().quantity();
    }

    public String name(String prefix) {
        return prefix + sequence.incrementAndGet();
    }
}

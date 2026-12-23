package cafe;

import cafe.member.Grade;
import cafe.member.Member;
import cafe.member.MemberService;
import cafe.menu.Menu;
import cafe.menu.MenuService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 1단계 play()의 앞부분. DB가 생기는 3단계에서 사라져요. */
@Component
class SampleData implements ApplicationRunner {
    private final MemberService memberService;
    private final MenuService menuService;

    SampleData(MemberService memberService, MenuService menuService) {
        this.memberService = memberService;
        this.menuService = menuService;
    }

    @Override
    public void run(ApplicationArguments args) {
        memberService.join(new Member("태인", Grade.VIP));
        memberService.join(new Member("민지", Grade.BASIC));
        menuService.register(new Menu("아메리카노", 4_500));
        menuService.register(new Menu("카페라떼", 5_000));
    }
}

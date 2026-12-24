package lab;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

/** 안쪽 메서드의 전파 설정에 따라 연결이 몇 개 쓰이는지 봐요. */
@Configuration @EnableAutoConfiguration @Import({WhichConnection.Outer.class, WhichConnection.Inner.class})
public class WhichConnection {
    static Lab lab;
    @Service
    static class Inner {
        @Transactional
        void required() { Lab.say("  안쪽 REQUIRED        %s", lab.where()); }
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        void requiresNew() {
            Lab.say("  안쪽 REQUIRES_NEW    %s", lab.where());
            lab.jdbc.sql("INSERT INTO approval VALUES ('A', 'LOG', 'U1', 'LOG', 'k', 'B17', 0)").update();
        }
        @Transactional(propagation = Propagation.NOT_SUPPORTED)
        void notSupported() { Lab.say("  안쪽 NOT_SUPPORTED   %s", lab.where()); }
        @Transactional(propagation = Propagation.MANDATORY)
        void mandatory() { Lab.say("  안쪽 MANDATORY       %s", lab.where()); }
        @Transactional(propagation = Propagation.NESTED)
        void nested() { Lab.say("  안쪽 NESTED          %s", lab.where()); }
    }
    @Service
    static class Outer {
        final Inner inner;
        Outer(Inner inner) { this.inner = inner; }
        @Transactional
        void call(java.util.function.Consumer<Inner> next) { Lab.say("바깥                   %s", lab.where()); next.accept(inner); }
        @Transactional
        void failAfter(java.util.function.Consumer<Inner> next) {
            lab.jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = 8 WHERE tenant_id = 'A' AND bike_id = 'B18'").update();
            next.accept(inner);
            throw new IllegalStateException("바깥 실패");
        }
    }

    public static void main(String[] args) throws Exception {
        Lab.both(WhichConnection.class, (app, l) -> {
            lab = l;
            var outer = app.getBean(Outer.class);
            outer.call(Inner::required);
            outer.call(Inner::requiresNew);
            outer.call(Inner::notSupported);
            Lab.say("바깥 없이 MANDATORY    %s", Lab.outcome(() -> { app.getBean(Inner.class).mandatory(); return 0; }));
            Lab.say("바깥 안에서 NESTED     %s", Lab.outcome(() -> { outer.call(Inner::nested); return 0; }));
            lab.reset("schema.sql");
            Lab.outcome(() -> { outer.failAfter(Inner::requiresNew); return 0; });
            Lab.say("바깥이 실패한 뒤       자전거 B18 %s, REQUIRES_NEW로 남긴 기록 %d건", lab.bike("B18"), lab.approvals());
            Lab.must(lab.bike("B18").equals("사용 가능·7") && lab.approvals() == 1, "따로 커밋돼야 해요");
        }, "spring.datasource.hikari.minimum-idle=3");
    }
}

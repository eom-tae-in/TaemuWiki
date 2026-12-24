package bike.ch20;

import bike.*;
import bike.approval.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.test.context.transaction.BeforeTransaction;
import org.springframework.transaction.annotation.*;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest(showSql = false) @Import({MySqlConfig.class, DuplicateTests.Inside.class})
class DuplicateTests {
    @Autowired ApprovalRepository approvals;
    @Autowired JdbcClient jdbc;
    @Autowired Inside inside;

    static final ApproveCommand K1 = new ApproveCommand("A", "U1", "k1", "B17");
    static Approval another() { return new Approval("R2", K1, 9); }     // 번호만 다르고 키는 같아요

    @BeforeTransaction void seed() { Seed.reset(jdbc); }

    // #region slice
    @Test void 같은_키를_두_번_save한다() {
        approvals.save(new Approval("R1", K1, 8));
        approvals.save(another());                      // 예외가 없어요. 그대로 끝나요
    }
    @Test void 같은_키를_두_번_save하고_flush한다() {
        approvals.saveAndFlush(new Approval("R1", K1, 8));
        assertThatThrownBy(() -> approvals.saveAndFlush(another()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("Duplicate entry 'A-U1-APPROVE-k1'");
    }
    // #endregion

    // #region inside
    /** 결함: 트랜잭션 안에서 중복을 잡으려고 했어요. */
    @Component static class Inside {
        @Autowired ApprovalRepository approvals;

        @Transactional public String save(Approval a) {
            try { approvals.save(a); return "저장함"; }
            catch (DataIntegrityViolationException e) { return "이미 있음"; }
        }
        @Transactional public String saveAndFlush(Approval a) {
            try { approvals.saveAndFlush(a); return "저장함"; }
            catch (DataIntegrityViolationException e) { return "이미 있음"; }
        }
    }
    // #endregion

    // #region caller
    @Nested @Transactional(propagation = Propagation.NOT_SUPPORTED)     // 테스트의 트랜잭션을 꺼요
    class 서비스를_부른다 {
        @BeforeEach void first() { Seed.reset(jdbc); inside.save(new Approval("R1", K1, 8)); }

        @Test void save로_저장하는_서비스() {
            System.out.println("  받은 것: " + told(() -> inside.save(another())));
        }
        @Test void saveAndFlush로_저장하는_서비스() {
            System.out.println("  받은 것: " + told(() -> inside.saveAndFlush(another())));
        }
    }
    // #endregion
    static String told(java.util.function.Supplier<String> call) {
        try { return call.get(); }
        catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + e.getMessage().lines().findFirst().orElse("").replaceAll("^(.{70}).*", "$1…"); }
    }
}

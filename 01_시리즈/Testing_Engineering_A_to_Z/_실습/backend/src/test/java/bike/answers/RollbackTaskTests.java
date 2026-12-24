package bike.answers;

import bike.*;
import bike.approval.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.BeforeTransaction;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.when;

/** 21장의 과제. C06에 {@code @Transactional}을 붙이면 되돌아간 상태를 볼 수 없어요. */
@SpringBootTest @Import(MySqlConfig.class) @Transactional
class RollbackTaskTests {
    @Autowired ApprovalDesk desk;
    @Autowired JdbcClient jdbc;
    @MockitoBean(name = "approvalNumbers") Supplier<String> numbers;
    @BeforeTransaction void seed() { Seed.reset(jdbc); }

    @Test void 되돌아왔는지_본다() {
        when(numbers.get()).thenThrow(new IllegalStateException("번호 발급 실패")).thenReturn("R1");
        assertThatThrownBy(() -> desk.approve(new ApproveCommand("A", "U1", "k1", "B17"))).hasMessage("번호 발급 실패");
        assertThat(Seed.bike(jdbc, "A", "B17")).isEqualTo("AVAILABLE 7");
    }
}

package bike.ch16;

import bike.*;
import bike.approval.*;
import bike.security.SecurityConfig;
import bike.web.ApprovalController;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/** 여섯 범위에서 하나씩. 무엇이 만들어지고 얼마나 걸리는지 봐요. */
public class ScopeTests {
    // #region plain
    static class Plain {
        @Test void 번호를_다듬는다() {
            var command = new ApproveCommand("A", "U1", "k1", " b17 ");
            assertThat(command.bikeNumber()).isEqualTo("B17");
        }
    }
    // #endregion

    // #region small
    @SpringJUnitConfig(classes = Numbers.class)
    static class SmallSpring {
        @Autowired Supplier<String> numbers;
        @Test void 승인_번호가_칸에_들어간다() { assertThat(numbers.get()).hasSizeLessThanOrEqualTo(24); }
        @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
    }
    // #endregion

    // #region web
    @WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
    static class WebSlice {
        @Autowired MockMvcTester mvc;
        @MockitoBean ApprovalDesk desk;                               // 서비스는 대역이에요

        @Test void 빈_번호는_400이다() {
            String json = "application/json", empty = "{\"bikeId\":\"\"}";
            var result = Ask.approval(mvc, "A", "test-U1", "k1", json, empty);
            assertThat(result).hasStatus(400);
        }
        @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
    }
    // #endregion

    // #region jpa
    @DataJpaTest @Import(MySqlConfig.class) @AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
    static class JpaSlice {
        @Autowired BikeRepository bikes;
        @Test void 저장하고_찾는다() {
            bikes.saveAndFlush(new Bike(new BikeId("A", "N1"), Bike.State.AVAILABLE, 7));
            assertThat(bikes.findById(new BikeId("A", "N1"))).isPresent();
        }
        @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
    }
    // #endregion

    // #region full
    @SpringBootTest @AutoConfigureMockMvc @Import(MySqlConfig.class)
    static class Full {
        @Autowired MockMvcTester mvc;

        @Test void 토큰이_없으면_401이다() {
            assertThat(Ask.approval(mvc, "A", null)).hasStatus(401);
        }
        @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
    }
    // #endregion

    // #region port
    @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @AutoConfigureRestTestClient
    @Import(MySqlConfig.class)
    static class Port {
        @Autowired RestTestClient client;

        @Test void 다른_지역이면_403이다() {
            Ask.approval(client, "B", "k1").expectStatus().isForbidden();
        }
        @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
    }
    // #endregion

    @org.springframework.context.annotation.Configuration
    static class Numbers { @org.springframework.context.annotation.Bean Supplier<String> numbers() { return () -> "R0123456789"; } }
}

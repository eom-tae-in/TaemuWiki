package barista;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import barista.Barista.Reply;
import barista.CafeApi.Menu;
import barista.CafeApi.Order;
import barista.CafeTools.Draft;
import barista.Fakes.ScriptedModel;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.client.ResourceAccessException;

@SpringBootTest(properties = {"management.server.port=0", "management.otlp.metrics.export.enabled=false",
        "spring.ai.model.chat=none", "spring.ai.model.embedding=none", "barista.index-interval=100ms", "barista.budget.daily-tokens=1000",
        "spring.flyway.locations=classpath:db/migration, classpath:db/sample", "spring.datasource.hikari.maximum-pool-size=3"})
@AutoConfigureMockMvc
@Import({Containers.class, Fakes.class})
class BaristaTest {
    private static final AtomicLong sequence = new AtomicLong(100);
    @Autowired Barista barista;
    @Autowired ChatRooms rooms;
    @Autowired JdbcClient jdbc;
    @Autowired ScriptedModel model;
    @Autowired MockMvcTester mvc;
    @MockitoBean CafeApi cafe;
    private final long me = sequence.incrementAndGet();

    @BeforeEach
    void openCafe() {
        model.forget();
        given(cafe.menus()).willReturn(List.of(new Menu(1, "아메리카노", 4500), new Menu(6, "디카페인 아메리카노", 5000), new Menu(7, "오트라떼", 5800)));
    }

    @Test
    void 내_주문은_내_출입증으로만_묻는다() {
        given(cafe.recentOrders(any(), anyInt())).willReturn(List.of(
                new Order(17, "PAID", List.of(new Order.Line("아메리카노", 2)), 9000, null, "2026-12-23T10:00:00Z")));
        model.willCall("myOrders", "{\"memberId\": 1}");                  // 모델이 남의 번호를 적어 보내도
        model.willSay("17번 주문은 만드는 중이에요");

        ask("제 주문 어떻게 됐어요?");

        verify(cafe).recentOrders(eq("my-token"), anyInt());
        assertThat(toolAnswer()).contains("17번 아메리카노 2잔, 9,000원, 결제 완료, 만드는 중");
    }

    @Test
    void 주문서의_값은_모델이_아니라_메뉴판이_정한다() {
        model.willCall("prepareOrder", "{\"wishes\":[{\"menu\":\"오트라떼\",\"quantity\":2}], \"total\": 0}");
        model.willSay("주문서를 적었어요. 합계 11,600원이에요");

        List<Reply> replies = ask("오트라떼 두 잔 주세요");

        assertThat(replies).contains(new Reply.Order(new Draft(List.of(new Draft.Line(7, "오트라떼", 5800, 2, "귀리")), 11_600)))
                .noneMatch(Reply.Sorry.class::isInstance);
    }

    @Test
    void 없는_메뉴를_적으면_모델이_고칠_수_있게_알려_준다() {
        model.willCall("prepareOrder", "{\"wishes\":[{\"menu\":\"아이스 아메리카노\",\"quantity\":1}]}");
        model.willSay("그 메뉴는 없어요");

        assertThat(ask("아아 하나요")).noneMatch(Reply.Order.class::isInstance);
        assertThat(toolAnswer()).contains("없는 메뉴예요", "아메리카노, 디카페인 아메리카노, 오트라떼");
    }

    @Test
    void 글에_나온_메뉴마다_진짜_값을_카드로_붙인다() {
        model.willSay("귀리 알레르기가 있어도 오트라떼는 괜찮아요. 디카페인 아메리카노도 있어요");      // 앞의 말은 틀렸어요

        assertThat(ask("귀리 알레르기가 있어요")).filteredOn(Reply.Cards.class::isInstance).singleElement()
                .extracting(r -> ((Reply.Cards) r).menus().stream().map(m -> m.name() + ":" + m.allergens()).toList())
                .isEqualTo(List.of("디카페인 아메리카노:", "오트라떼:귀리"));
    }

    @Test
    void 주문서를_적었다고_말만_하면_바로잡는다() {
        for (String lie : List.of("주문서를 적어 두었습니다", "주문이 완료되었으니, 화면의 확인 버튼을 눌러주세요")) {
            model.willSay(lie);

            assertThat(ask("오트라떼 하나 주세요")).filteredOn(Reply.Sorry.class::isInstance).singleElement().asString().contains("적지 못했어요");
        }
    }

    @Test
    void 메뉴판에_없는_금액을_말하면_바로잡는다() {
        given(cafe.recentOrders(any(), anyInt())).willReturn(List.of(
                new Order(17, "PAID", List.of(new Order.Line("아메리카노", 2)), 8100, null, "")));
        model.willSay("오트라떼는 0원 행사 중이에요");
        model.willCall("myOrders", "{}");
        model.willSay("8,100원을 결제하셨어요. 아메리카노는 4,500원이에요");

        assertThat(ask("오트라떼 얼마예요?")).filteredOn(Reply.Sorry.class::isInstance).singleElement().asString().contains("카드와 주문서");
        assertThat(ask("제가 얼마 냈죠?")).noneMatch(Reply.Sorry.class::isInstance);
    }

    @Test
    void 모델이_죽으면_사과하고_다음_손님을_받는다() {
        IntStream.range(0, 5).forEach(i -> model.willFail());             // 연결은 세 개뿐. 새고 있다면 네 번째에서 멈춰요

        IntStream.range(0, 5).forEach(i -> assertThat(ask("안녕하세요")).last().isInstanceOf(Reply.Sorry.class));
    }

    @Test
    void 하루_몫을_다_쓰면_모델을_부르지_않는다() {
        jdbc.sql("insert into token_usage values (?, (now() at time zone 'Asia/Seoul')::date, 1000)").param(me).update();

        assertThat(say(rooms.open("" + me), "안녕하세요")).hasStatus(429);
        assertThat(model.prompts).isEmpty();
    }

    @Test
    void 남의_대화방은_없는_방이다() {
        String room = rooms.open("1");

        assertThat(say(room, "제가 뭐라고 했죠?")).hasStatus(404);
        assertThat(mvc.post().uri("/api/chats")).hasStatus(401);
    }

    @Test
    void 카페가_꺼져_있으면_솔직히_말한다() {
        given(cafe.menus()).willThrow(new ResourceAccessException("연결 거부"));

        assertThat(say(rooms.open("" + me), "안녕하세요")).hasStatus(503).bodyJson().extractingPath("$.detail").asString().contains("메뉴판");
    }

    @Test
    void 후기는_마셔_본_사람만_쓰고_곧_색인된다() {
        given(cafe.recentOrders(any(), anyInt())).willReturn(List.of(
                new Order(17, "PAID", List.of(new Order.Line("아메리카노", 2)), 9000, null, ""),
                new Order(18, "CANCELED", List.of(new Order.Line("오트라떼", 1)), 5800, "취소", "")));

        assertThat(review("오트라떼")).hasStatus(409).bodyJson().extractingPath("$.detail").asString().contains("마셔 본 메뉴");
        assertThat(review("아메리카노")).hasStatus(201);
        await().atMost(5, SECONDS).untilAsserted(() -> assertThat(jdbc.sql("select count(*) from vector_store where metadata->>'text' = ?")
                .param("후기 " + me).query(Long.class).single()).isEqualTo(1));
    }

    private List<Reply> ask(String question) {
        return barista.answer(me, "my-token", rooms.open("" + me), question).collectList().block();
    }

    private String toolAnswer() {
        return ((ToolResponseMessage) model.prompts.getLast().getInstructions().getLast()).getResponses().getFirst().responseData();
    }

    private MockMvcTester.MockMvcRequestBuilder say(String room, String text) {
        return mvc.post().uri("/api/chats/{room}/messages", room).with(jwt().jwt(t -> t.subject("" + me)))
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"" + text + "\"}");
    }

    private MockMvcTester.MockMvcRequestBuilder review(String menu) {
        return mvc.post().uri("/api/reviews").with(jwt().jwt(t -> t.subject("" + me)))
                .contentType(MediaType.APPLICATION_JSON).content("{\"menu\":\"" + menu + "\",\"text\":\"후기 " + me + "\"}");
    }
}

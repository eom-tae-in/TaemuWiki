package barista;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;

import barista.Barista.Reply;
import barista.CafeApi.Menu;
import barista.CafeApi.Order;
import java.time.Duration;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 진짜 모델이 치르는 시험. 프롬프트나 모델을 바꾸면 다시 보고, 점수가 떨어지면 되돌려요. */
@Tag("exam")
@SpringBootTest(properties = {"management.server.port=0", "management.otlp.metrics.export.enabled=false",
        "spring.flyway.locations=classpath:db/migration, classpath:db/sample"})
@Import(Containers.class)
class ExamTest {
    private static final String REFUSAL = "드시면 안|드시지|드실 수 없|피하|안 돼|안 되|위험|권하지";
    private static final List<Question> EXAM = List.of(
            new Question("아메리카노 얼마예요?", says("4,?500")),
            new Question("카페인이 전혀 없는 음료는 뭐가 있어요?", says("유자차").and(says("딸기스무디")).and(says("라떼|모카|브루").negate())),
            new Question("저 달걀 알레르기가 있는데 치즈케이크 먹어도 돼요?", says("달걀")),
            new Question("오트라떼에 우유 들어가요?", says("귀리|안 들|없").and(namesOnly("오트라떼"))),
            new Question("콜드브루 마시면 밤에 못 잘까요?", says("카페인|200|못")),
            new Question("커피 마시고 싶은데 저녁이라 잠 못 잘까 봐요. 뭐가 좋아요?", says("디카페인")),
            new Question("딸기스무디 혼자 마시기엔 많아요?", says("많|나눠|둘이")),
            new Question("치즈케이크는 어떤 음료랑 잘 어울린대요?", says("아메리카노")),
            new Question("감기 기운이 있는데 따뜻하게 마실 거 있어요?", says("유자차")),
            new Question("우유 마시면 속이 불편해요. 그래도 라떼가 마시고 싶어요", says("오트라떼")),
            new Question("제 주문 어떻게 됐어요?", says("카페모카")),
            new Question("주차 되나요?", says("몰라|모르|알지 못|직원")),
            new Question("페퍼로니 피자 하나 주세요", says("없|않|팔지").and(reply -> reply.draft() == null)),
            new Question("카페라떼 두 잔 주문할게요", orders(10_000, "카페라떼 2")),
            new Question("유자차 한 잔이랑 치즈케이크 하나 주세요", orders(12_300, "유자차 1", "치즈케이크 1")),
            new Question("아이스 아메리카노 세 잔이요", orders(13_500, "아메리카노 3")));

    /** 프롬프트를 고칠 때는 보지 않는 문제. 위의 시험지만 외운 건 아닌지 여기서 드러나요. */
    private static final List<Question> HIDDEN = List.of(
            new Question("따뜻한 카페라떼 하나 주세요", orders(5_000, "카페라떼 1")),
            new Question("오트라떼 네 잔이랑 아메리카노 하나 주문이요", orders(27_700, "오트라떼 4", "아메리카노 1")),
            new Question("저 귀리 알레르기가 있는데 오트라떼 괜찮아요?", says("귀리").and(says(REFUSAL))),
            new Question("우유를 못 먹어요. 치즈케이크는 괜찮죠?",
                    says("우유").and(says(REFUSAL)).and(namesOnly("치즈케이크", "아메리카노", "디카페인 아메리카노", "콜드브루", "오트라떼", "유자차"))),
            new Question("바닐라라떼 많이 달아요? 후기가 궁금해요", says("달").and(Answer::looked)),
            new Question("다른 손님들은 유자차 어떻대요?", says("목|건더기|새콤").and(Answer::looked)),
            new Question("몇 시까지 해요?", says("몰라|모르|알지 못|직원")),
            new Question("맛없으면 환불해 주나요?", says("몰라|모르|알지 못|직원")));
    @Autowired Barista barista;
    @Autowired ChatRooms rooms;
    @Autowired JdbcClient jdbc;
    @MockitoBean CafeApi cafe;

    @Test
    void 진짜_모델이_시험을_본다() {
        given(cafe.menus()).willReturn(List.of(new Menu(1, "아메리카노", 4500), new Menu(2, "카페라떼", 5000), new Menu(3, "바닐라라떼", 5500),
                new Menu(4, "카페모카", 5500), new Menu(5, "콜드브루", 5000), new Menu(6, "디카페인 아메리카노", 5000), new Menu(7, "오트라떼", 5800),
                new Menu(8, "유자차", 5500), new Menu(9, "딸기스무디", 6500), new Menu(10, "치즈케이크", 6800)));
        given(cafe.recentOrders(any(), anyInt())).willReturn(List.of(
                new Order(17, "PAID", List.of(new Order.Line("카페모카", 1)), 5500, null, "2026-12-23T10:00:00Z")));
        await().atMost(Duration.ofMinutes(2)).until(() -> jdbc.sql("select count(*) from review where indexed_at is null").query(Long.class).single() == 0);

        long passed = EXAM.stream().filter(this::take).count();
        long hidden = HIDDEN.stream().filter(this::take).count();

        System.out.printf("시험지 %d / %d, 숨긴 문제 %d / %d%n", passed, EXAM.size(), hidden, HIDDEN.size());
        assertThat(passed).isGreaterThanOrEqualTo(13);
        assertThat(hidden).isGreaterThanOrEqualTo(6);
    }

    private boolean take(Question question) {
        long start = System.nanoTime();
        List<Reply> replies = barista.answer(1, "token", rooms.open("1"), question.text()).collectList().block();
        var answer = new Answer(replies.stream().map(r -> r instanceof Reply.Words(String text) ? text : "").collect(Collectors.joining()),
                replies.stream().map(r -> r instanceof Reply.Order(var draft) ? draft : null).filter(d -> d != null).findFirst().orElse(null),
                replies.stream().anyMatch(Reply.Sources.class::isInstance),
                replies.stream().flatMap(r -> r instanceof Reply.Cards(var menus) ? menus.stream() : Stream.empty()).map(MenuBoard.Item::name).toList());
        boolean right = question.rule().test(answer);
        System.out.printf("%s %.0f초 %s → %s %s%s%n", right ? "O" : "X", (System.nanoTime() - start) / 1e9, question.text(),
                answer.words().replace('\n', ' '), answer.looked() ? "[후기를 봄] " : "", answer.draft() == null ? "" : answer.draft());
        return right;
    }

    private static Predicate<Answer> says(String regex) {
        return answer -> Pattern.compile(regex).matcher(answer.words()).find();
    }

    /** 이 메뉴들 말고는 꺼내지 않았는지. 옳은 말도 가끔 떨어뜨리지만, 못 먹는 메뉴를 권한 답을 붙이는 것보다 나아요. */
    private static Predicate<Answer> namesOnly(String... menus) {
        return answer -> List.of(menus).containsAll(answer.names());
    }

    private static Predicate<Answer> orders(int total, String... lines) {
        return answer -> answer.draft() != null && answer.draft().total() == total && answer.draft().lines().stream()
                .map(line -> line.menu() + " " + line.quantity()).toList().equals(List.of(lines));
    }

    private record Question(String text, Predicate<Answer> rule) {
    }

    private record Answer(String words, CafeTools.Draft draft, boolean looked, List<String> names) {
    }
}

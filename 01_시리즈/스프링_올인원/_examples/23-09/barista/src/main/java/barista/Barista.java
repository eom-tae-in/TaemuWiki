package barista;

import barista.CafeApi.Order;
import barista.CafeTools.Draft;
import barista.MenuBoard.Item;
import barista.Reviews.Found;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

/** 질문 하나를 받아 모델과 이야기하고, 답을 조각조각 흘려보내요. */
@Service
class Barista {
    private static final Logger log = LoggerFactory.getLogger(Barista.class);
    private static final Pattern DRAFTED = Pattern.compile("주문서|확인 버튼");
    private static final Pattern WON = Pattern.compile("(\\d[\\d,]{0,8})\\s*원");
    private final ChatClient chat;
    private final MenuBoard board;
    private final CafeApi cafe;
    private final Reviews reviews;
    private final TokenBudget budget;

    Barista(ChatClient.Builder builder, SessionService sessions, MenuBoard board, CafeApi cafe, Reviews reviews, TokenBudget budget,
            @Value("classpath:prompts/barista.st") Resource instructions) {
        this.chat = builder.defaultSystem(instructions)
                .defaultAdvisors(SessionAdvisors.builder(sessions)
                        .compaction(new TurnCountTrigger(8), WindowCompactionStrategy.builder().lastTurns(4).build()).build())
                .build();
        this.board = board;
        this.cafe = cafe;
        this.reviews = reviews;
        this.budget = budget;
    }

    Flux<Reply> answer(long memberId, String token, String roomId, String question) {
        budget.check(memberId);
        List<Item> menus = board.items();
        var desk = new Desk();
        Flux<Reply> words = chat.prompt()
                .system(s -> s.param("menus", menus.stream().map(Item::line).collect(Collectors.joining("\n"))))
                .user(question)
                .advisors(SessionAdvisors.session(roomId))
                .tools(new CafeTools(token, menus, cafe, reviews, desk))
                .stream().chatResponse()
                .doOnNext(desk::count)
                .mapNotNull(response -> response.getResult() == null ? null : response.getResult().getOutput().getText())
                .filter(text -> !text.isEmpty())
                .doOnNext(desk.written::append)
                .map(text -> (Reply) new Reply.Words(text))
                .concatWith(Flux.defer(() -> Flux.fromIterable(checkup(menus, desk))))
                .doOnError(e -> log.warn("대답하다 멈췄어요", e))
                .onErrorReturn(new Reply.Sorry("바리스타가 잠깐 자리를 비웠어요. 주문은 메뉴판에서 바로 할 수 있어요"))
                .doFinally(end -> {
                    desk.papers.tryEmitComplete();
                    budget.spend(memberId, desk.tokens);
                });
        return Flux.merge(words, desk.papers.asFlux());
    }

    /** 다 말한 뒤 코드가 하는 검산. 모델이 한 말을 진짜 값, 진짜 한 일과 견줘요. */
    private static List<Reply> checkup(List<Item> menus, Desk desk) {
        String written = desk.written.toString();
        var replies = new ArrayList<Reply>();
        if (DRAFTED.matcher(written).find() && !desk.drafted) {
            replies.add(new Reply.Sorry("이번에는 주문서를 적지 못했어요. 메뉴와 잔 수를 한 번 더 말해 주세요"));
        }
        if (WON.matcher(written).results().map(won -> Integer.valueOf(won.group(1).replace(",", "")))
                .anyMatch(won -> !desk.amounts.contains(won) && menus.stream().noneMatch(menu -> menu.price() == won))) {
            replies.add(new Reply.Sorry("금액은 카드와 주문서에 적힌 값만 맞아요"));
        }
        List<Item> mentioned = MenuBoard.mentioned(menus, written);
        if (!mentioned.isEmpty()) {
            replies.add(new Reply.Cards(mentioned));
        }
        return replies;
    }

    /** 손님 화면으로 가는 것. 모델이 쓴 글과 코드가 만든 주문서를 섞지 않아요. */
    sealed interface Reply {
        record Words(String text) implements Reply {
        }

        /** 글에 나온 메뉴의 진짜 값. 모델이 가격이나 알레르기 재료를 틀리게 말해도 카드는 맞아요. */
        record Cards(List<Item> menus) implements Reply {
        }

        record Order(Draft draft) implements Reply {
        }

        record Sources(List<Found> reviews) implements Reply {
        }

        record Sorry(String text) implements Reply {
        }
    }

    /** 질문 하나를 처리하는 동안 쓰는 책상. 도구가 올려놓은 종이는 바로 화면으로 가요. */
    private static class Desk implements CafeTools.Notepad {
        private final Sinks.Many<Reply> papers = Sinks.many().unicast().onBackpressureBuffer();
        private final StringBuffer written = new StringBuffer();
        private volatile long tokens;
        private final Set<Integer> amounts = ConcurrentHashMap.newKeySet();
        private volatile boolean drafted;

        void count(ChatResponse response) {
            tokens = Math.max(tokens, response.getMetadata().getUsage().getTotalTokens());
        }

        @Override
        public void sources(List<Found> found) {
            papers.tryEmitNext(new Reply.Sources(found));
        }

        @Override
        public void orders(List<Order> orders) {
            orders.forEach(order -> amounts.add(order.finalPrice()));
        }

        @Override
        public void draft(Draft draft) {
            drafted = true;
            amounts.add(draft.total());
            papers.tryEmitNext(new Reply.Order(draft));
        }
    }
}

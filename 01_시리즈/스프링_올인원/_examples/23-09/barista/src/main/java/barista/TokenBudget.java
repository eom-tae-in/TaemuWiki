package barista;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 손님마다 하루에 쓸 수 있는 토큰. 모델은 부를 때마다 돈(이나 CPU)이 나가요. */
@Component
class TokenBudget {
    private static final String TODAY = "(now() at time zone 'Asia/Seoul')::date";
    private final JdbcClient jdbc;
    private final long daily;

    TokenBudget(JdbcClient jdbc, BudgetProperties properties) {
        this.jdbc = jdbc;
        this.daily = properties.dailyTokens();
    }

    void check(long memberId) {
        long used = jdbc.sql("select coalesce(sum(tokens), 0) from token_usage where member_id = ? and day = " + TODAY)
                .param(memberId).query(Long.class).single();
        if (used >= daily) {
            throw new BudgetExceededException("오늘은 이야기를 많이 나눴어요. 내일 다시 만나요");
        }
    }

    void spend(long memberId, long tokens) {
        jdbc.sql("insert into token_usage values (?, " + TODAY + ", ?) on conflict (member_id, day) do update set tokens = token_usage.tokens + excluded.tokens")
                .params(memberId, tokens).update();
    }

    static class BudgetExceededException extends RuntimeException {
        BudgetExceededException(String message) {
            super(message);
        }
    }

    @ConfigurationProperties("barista.budget")
    record BudgetProperties(long dailyTokens) {
    }
}

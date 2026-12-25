package ride.rewards.adapter;

import kinds.BookRules;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import ride.rewards.application.RewardBook;

/** 진짜 SQL과 진짜 표가 규격을 지키는지. */
class K3RealBook extends BookRules {
    @Override protected RewardBook book() { return new JdbcRewardBook(new JdbcTemplate(new EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).addScript("rewards.sql").build())); }
}

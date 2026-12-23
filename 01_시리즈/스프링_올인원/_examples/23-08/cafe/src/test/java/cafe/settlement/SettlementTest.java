package cafe.settlement;

import static org.assertj.core.api.Assertions.assertThat;

import cafe.member.Grade;
import cafe.support.IntegrationTest;
import cafe.support.TestData;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class SettlementTest {
    private static final LocalDate DAY = LocalDate.of(2020, 1, 15);
    @Autowired SettlementScheduler scheduler;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;
    @Autowired JobRepository repository;

    @Test
    void 한국_시간으로_하루치를_주문마다_수수료를_떼어_한_번만_정산한다() throws Exception {
        order("2020-01-14T23:59:59+09:00", "PAID", 1_000_000);        // 전날
        order("2020-01-15T00:00:00+09:00", "PAID", 1_030);            // 수수료 25원 (25.75에서 버림)
        order("2020-01-15T12:00:00+09:00", "PAID", 1_030);            // 25원
        order("2020-01-15T15:00:00+09:00", "CANCELED", 1_000_000);       // 취소
        order("2020-01-15T16:00:00+09:00", "ORDERED", 1_000_000);        // 아직 돈을 안 받음
        order("2020-01-16T00:00:00+09:00", "PAID", 1_000_000);        // 다음 날

        scheduler.settle(DAY);
        scheduler.settle(DAY);                                           // 서버가 두 대면 두 번 불려요

        assertThat(jdbc.sql("select sales_date, orders, amount, fee from daily_settlement where sales_date = ?").param(DAY).query(SettlementView.class).list())
                .containsExactly(new SettlementView(DAY, 2, 2_060, 50)); // 합계에 2.5%를 곱하면 51원이라 틀려요
    }

    @Test
    void 도중에_죽은_정산은_조용해진_뒤에_이어서_한다() throws Exception {
        LocalDate day = LocalDate.of(2020, 2, 1);
        order("2020-02-01T10:00:00+09:00", "PAID", 10_000);
        JobParameters parameters = new JobParametersBuilder().addLocalDate("date", day).toJobParameters();
        JobInstance instance = repository.createJobInstance("dailySettlement", parameters);
        JobExecution dead = repository.createJobExecution(instance, parameters, new ExecutionContext());
        dead.setStatus(BatchStatus.STARTED);                             // 시작만 적고 서버가 죽었어요
        dead.setStartTime(LocalDateTime.now());
        repository.update(dead);

        scheduler.settle(day);
        assertThat(settled(day)).isZero();                               // 아직은 살아 있을지도 몰라요

        jdbc.sql("update batch_job_execution set last_updated = last_updated - interval '11 minutes' where job_execution_id = ?")
                .param(dead.getId()).update();
        scheduler.settle(day);
        assertThat(settled(day)).isEqualTo(1);
    }

    private int settled(LocalDate day) {
        return jdbc.sql("select count(*) from daily_settlement where sales_date = ?").param(day).query(Integer.class).single();
    }

    private void order(String at, String status, int price) {
        Long member = data.member(Grade.BASIC).id();
        Long menu = data.menu(price, 0).id();
        Long id = jdbc.sql("""
                insert into orders (id, member_id, status, discount, ordered_at, version)
                values (nextval('orders_seq'), ?, ?, 0, ?, 0) returning id""")
                .params(member, status, OffsetDateTime.parse(at)).query(Long.class).single();
        jdbc.sql("""
                insert into order_line (id, order_id, menu_id, menu_name, unit_price, quantity)
                values (nextval('order_line_seq'), ?, ?, '메뉴', ?, 1)""").params(id, menu, price).update();
    }
}

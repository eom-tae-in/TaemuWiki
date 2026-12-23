package cafe.settlement;

import cafe.settlement.SettlementLine.Sale;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import javax.sql.DataSource;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.database.JdbcBatchItemWriter;
import org.springframework.batch.infrastructure.item.database.JdbcCursorItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JdbcBatchItemWriterBuilder;
import org.springframework.batch.infrastructure.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

/** 하루치 주문을 정산해요. 1걸음: 주문마다 수수료 계산. 2걸음: 하루 합계. */
@Configuration
public class SettlementJobConfig {
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int CHUNK = 1_000;

    @Bean
    Job dailySettlement(JobRepository repository, Step settleLines, Step sumUp) {
        return new JobBuilder("dailySettlement", repository).start(settleLines).next(sumUp).build();
    }

    @Bean
    Step settleLines(JobRepository repository, PlatformTransactionManager transactions,
                     JdbcCursorItemReader<Sale> salesOfTheDay, JdbcBatchItemWriter<SettlementLine> settlementLines) {
        return new StepBuilder("settleLines", repository)
                .<Sale, SettlementLine>chunk(CHUNK).transactionManager(transactions)
                .reader(salesOfTheDay).processor(SettlementLine::of).writer(settlementLines)
                .build();
    }

    @Bean
    @StepScope
    JdbcCursorItemReader<Sale> salesOfTheDay(DataSource dataSource, @Value("#{jobParameters['date']}") LocalDate date) {
        return new JdbcCursorItemReaderBuilder<Sale>().name("salesOfTheDay").dataSource(dataSource).fetchSize(CHUNK)
                .sql("""
                        select o.id as order_id, sum(l.unit_price * l.quantity) - o.discount as amount
                        from orders o join order_line l on l.order_id = o.id
                        where o.ordered_at >= ? and o.ordered_at < ? and o.status in ('PAID', 'COMPLETED')
                        group by o.id order by o.id""")
                .queryArguments(startOf(date), startOf(date.plusDays(1)))
                .dataRowMapper(Sale.class).build();
    }

    @Bean
    @StepScope
    JdbcBatchItemWriter<SettlementLine> settlementLines(DataSource dataSource, @Value("#{jobParameters['date']}") LocalDate date) {
        return new JdbcBatchItemWriterBuilder<SettlementLine>().dataSource(dataSource)
                .sql("insert into settlement_line (order_id, sales_date, amount, fee) values (?, ?, ?, ?)")
                .itemPreparedStatementSetter((line, ps) -> {
                    ps.setLong(1, line.orderId());
                    ps.setObject(2, date);
                    ps.setInt(3, line.amount());
                    ps.setInt(4, line.fee());
                }).build();
    }

    @Bean
    Step sumUp(JobRepository repository, PlatformTransactionManager transactions, JdbcClient jdbc) {
        return new StepBuilder("sumUp", repository).tasklet((contribution, context) -> {
            LocalDate date = contribution.getStepExecution().getJobExecution().getJobParameters().getLocalDate("date");
            jdbc.sql("""
                    insert into daily_settlement (sales_date, orders, amount, fee)
                    select ?, count(*), coalesce(sum(amount), 0), coalesce(sum(fee), 0)
                    from settlement_line where sales_date = ?""").params(date, date).update();
            return RepeatStatus.FINISHED;
        }, transactions).build();
    }

    /** 가게의 하루는 한국 시간 0시에 시작해요. DB의 시각은 UTC예요. */
    private static OffsetDateTime startOf(LocalDate date) {
        return date.atStartOfDay(SEOUL).toInstant().atOffset(ZoneOffset.UTC);
    }
}

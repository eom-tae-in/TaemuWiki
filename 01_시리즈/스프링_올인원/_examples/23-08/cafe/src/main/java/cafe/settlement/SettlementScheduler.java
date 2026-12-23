package cafe.settlement;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Objects;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SettlementScheduler {
    private static final Logger log = LoggerFactory.getLogger(SettlementScheduler.class);
    private static final Duration SILENCE = Duration.ofMinutes(10);
    private final JobOperator jobs;
    private final JobRepository repository;
    private final Job dailySettlement;
    private final Clock clock;

    public SettlementScheduler(JobOperator jobs, JobRepository repository, Job dailySettlement, Clock clock) {
        this.jobs = jobs;
        this.repository = repository;
        this.dailySettlement = dailySettlement;
        this.clock = clock;
    }

    /** 새벽 내내 10분마다 물어봐요. 끝난 날이면 바로 돌아오고, 실패했으면 멈춘 데서 이어 해요. */
    @Scheduled(cron = "${cafe.settlement.cron}", zone = "Asia/Seoul")
    public void yesterday() throws JobExecutionException {
        settle(LocalDate.ofInstant(clock.instant(), SettlementJobConfig.SEOUL).minusDays(1));
    }

    /** 날짜가 곧 이 일의 이름이에요. 같은 날짜는 한 번만 끝나요. */
    public void settle(LocalDate date) throws JobExecutionException {
        JobParameters parameters = new JobParametersBuilder().addLocalDate("date", date).toJobParameters();
        JobExecution last = repository.getLastJobExecution(dailySettlement.getName(), parameters);
        if (last != null && last.isRunning()) {
            if (!looksDead(last)) {
                log.info("{} 정산은 다른 서버가 하는 중이에요", date);
                return;
            }
            log.warn("{} 정산이 {} 동안 멈춰 있어요. 죽은 것으로 보고 이어서 해요", date, SILENCE);
            jobs.recover(last);
        }
        try {
            JobExecution execution = jobs.start(dailySettlement, parameters);
            log.info("{} 정산: {}", date, execution.getExitStatus().getExitCode());
        } catch (JobInstanceAlreadyCompleteException e) {
            log.debug("{} 정산은 이미 끝났어요", date);
        } catch (JobExecutionAlreadyRunningException | ConcurrencyFailureException e) {
            log.info("{} 정산을 다른 서버가 먼저 시작했어요", date);          // 같은 순간에 시작하면 DB가 한쪽을 떨어뜨려요
        }
    }

    /** 살아 있으면 1,000건마다 일지에 적어요. 오래 조용하면 죽은 거예요. */
    private boolean looksDead(JobExecution execution) {
        LocalDateTime lastSign = Stream.concat(Stream.of(execution.getLastUpdated()),
                        execution.getStepExecutions().stream().map(StepExecution::getLastUpdated))
                .filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(execution.getCreateTime());
        return lastSign.isBefore(LocalDateTime.now().minus(SILENCE));
    }
}

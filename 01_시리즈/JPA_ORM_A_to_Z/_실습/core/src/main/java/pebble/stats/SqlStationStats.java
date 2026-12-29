package pebble.stats;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 방법 2: DB가 먼저 더하고, 다섯 줄만 받아요. MySQL 8.4와 PostgreSQL 17에서 같은 SQL을 써요. */
@Component("sql")
public class SqlStationStats implements StationStats {

    private final JdbcClient jdbc;

    public SqlStationStats(DataSource dataSource) { this.jdbc = JdbcClient.create(dataSource); }

    // #region reduce
    /** 붙이기 전에 줄여요. 두 임시 결과 모두 대여 하나가 한 줄이에요. */
    private static final String TARGET_AND_PAID = """
            with target as (                       -- 한 줄 = 반납한 대여
              select rental_id, station_id, rider_id, fee_krw
              from rental
              where tenant_id = :tenant and ride_state = 'CLOSED'
                and started_utc >= :from and started_utc < :until
            ), paid as (                           -- 한 줄 = 결제가 성공한 대여
              select p.rental_id, sum(p.amount_krw) as amount
              from payment_attempt p
              join target t on t.rental_id = p.rental_id
              where p.tenant_id = :tenant and p.pay_state = 'CAPTURED'
              group by p.rental_id
            )
            """;
    // #endregion

    // #region sum
    private static final String REPORT = TARGET_AND_PAID + """
            select 0 as is_total, s.station_id, s.name_ko as name,
                   count(t.rental_id) as rentals,
                   count(distinct t.rider_id) as riders,
                   coalesce(sum(t.fee_krw), 0) as billed_krw,
                   coalesce(sum(p.amount), 0) as paid_krw
            from station s
            left join target t on t.station_id = s.station_id
            left join paid p on p.rental_id = t.rental_id
            where s.tenant_id = :tenant
            group by s.station_id, s.name_ko
            union all
            select 1, null, '합계', count(*), count(distinct t.rider_id),
                   coalesce(sum(t.fee_krw), 0), coalesce(sum(p.amount), 0)
            from target t
            left join paid p on p.rental_id = t.rental_id
            order by is_total, station_id
            """;
    // #endregion

    // #region report
    @Override
    @Transactional(readOnly = true)
    public Report report(String tenantId, Period period) {
        List<StationDay> rows = jdbc.sql(REPORT)
                .param("tenant", tenantId)
                .param("from", utc(period.from()))
                .param("until", utc(period.until()))
                .query(StationDay.class)               // 열 이름과 record의 이름을 맞춰요
                .list();
        return new Report(rows.subList(0, rows.size() - 1), rows.getLast());
    }

    /** 열에 UTC를 적어 둔 약속을 여기서도 직접 지켜요. JPA의 시각 변환을 거치지 않으니까요. */
    private static LocalDateTime utc(java.time.Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
    // #endregion
}

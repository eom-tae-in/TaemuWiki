package pebble.part9;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import pebble.LabTest;
import pebble.auth.Rider;
import pebble.bike.ApprovalService;
import pebble.bike.ApproveCommand;
import pebble.lab.LabData;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 35장. 신고를 증거로 나누고, 어긋난 줄만 찾아요. */
class Ch35JudgeTest extends LabTest {

    private static final StationId S1 = new StationId("A", "S1");

    @Autowired ApprovalService approvals;

    @Test @DisplayName("이름이 그대로라는 신고: 원인이 다르면 남은 증거도 다르다")
    void renameReports() {
        Observation log = Observation.start("35-rename");
        log.line("원인 | UPDATE | 끝 | 새 트랜잭션에서 읽은 이름");

        evidence(log, "트랜잭션 밖에서 바꿈", "가람역", () -> {
            // #region no-tx
            Station station = tx.execute(s -> em.find(Station.class, S1));
            station.rename("중앙역");           // 트랜잭션이 이미 끝났어요
            // #endregion
        });
        evidence(log, "바꾼 뒤 예외가 남", "가람역", () -> {
            // #region failed
            assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
                em.find(Station.class, S1).rename("중앙역");
                em.flush();
                throw new IllegalStateException("알림을 보내지 못했어요");
            })).isInstanceOf(IllegalStateException.class);
            // #endregion
        });
        evidence(log, "옛 화면이 다시 저장함", "가람역", () -> {
            // #region stale-form
            tx.executeWithoutResult(s -> em.find(Station.class, S1).rename("중앙역"));
            // 아까 열어 둔 화면이 옛 이름을 통째로 보내요
            tx.executeWithoutResult(s -> em.merge(new Station(S1, "가람역")));
            // #endregion
        });
        evidence(log, "제대로 저장함", "중앙역", () ->
                tx.executeWithoutResult(s -> em.find(Station.class, S1).rename("중앙역")));
        log.save();
    }

    private void evidence(Observation log, String cause, String expected, Runnable work) {
        LabData.reset(jdbc);
        SqlTrace.clear();
        work.run();
        long updates = SqlTrace.count("update");
        List<String> ends = SqlTrace.events().stream().map(e -> e.kind).filter(k -> k.equals("commit") || k.equals("rollback")).toList();
        String name = committedName("A", "S1");
        log.line("%s | %d번 | %s | %s", cause, updates, String.join(", ", ends), name);
        assertThat(name).isEqualTo(expected);
    }

    @Test @DisplayName("두 대가 빌려졌다는 신고: 승인 기록의 키를 보면 어디 문제인지 갈린다")
    void doubleRental() {
        Observation log = Observation.start("35-double");
        Rider rider = new Rider("U1", "A");
        approvals.approve(new ApproveCommand(rider, "A", "B17", "k1"));
        approvals.approve(new ApproveCommand(rider, "A", "B18", "k2"));      // 화면이 다시 보내며 새 키를 만들었어요
        jdbc.queryForList("select concat(bike_id, ' | ', rider_id, ' | ', idem_key) from approval order by bike_id", String.class).forEach(log::line);
        log.save();
        assertThat(jdbc.queryForObject("select count(distinct idem_key) from approval where rider_id = 'U1'", Integer.class)).isEqualTo(2);
    }

    // #region check
    /** 규칙이 깨진 줄만 돌려줘요. 정상이면 빈 목록이에요. */
    static final String CHECK = """
            select '승인 없는 확보' as rule_name, b.bike_id as target_id
            from bike b
            where b.tenant_id = ? and b.bike_state = 'HELD'
              and not exists (select 1 from approval a
                              where a.tenant_id = b.tenant_id
                                and a.bike_id = b.bike_id
                                and a.held_version = b.version_no)
            union all
            select '요금보다 많은 결제', r.rental_id
            from rental r
            join payment_attempt p on p.tenant_id = r.tenant_id
                                  and p.rental_id = r.rental_id
                                  and p.pay_state = 'CAPTURED'
            where r.tenant_id = ?
            group by r.rental_id, r.fee_krw
            having sum(p.amount_krw) > coalesce(r.fee_krw, 0)
            order by 1, 2""";
    // #endregion

    @Test @DisplayName("정합성 검사: 정상이면 0줄이고, 깨뜨린 두 줄만 나온다")
    void consistency() {
        Observation log = Observation.start("35-check");
        approvals.approve(new ApproveCommand(new Rider("U1", "A"), "A", "B17", "k1"));
        log.line("B17을 정상으로 승인한 뒤  %s", broken());
        assertThat(broken()).isEmpty();
        tx.executeWithoutResult(s -> {
            // 사람이 DB에서 직접 고치다 생긴 일이에요
            jdbc.update("update bike set bike_state = 'HELD', version_no = 8 where tenant_id = 'A' and bike_id = 'B18'");
            jdbc.update("insert into payment_attempt (tenant_id, attempt_id, rental_id, pay_state, amount_krw) values ('A', 'P99', 'R03', 'CAPTURED', 1000)");
        });
        log.line("B18과 R03을 깨뜨린 뒤     %s", broken()).save();
        assertThat(broken()).containsExactlyInAnyOrder("승인 없는 확보: B18", "요금보다 많은 결제: R03");
    }

    private List<String> broken() {
        return jdbc.query(CHECK, (rs, i) -> rs.getString(1) + ": " + rs.getString(2), "A", "A");
    }

    @Test @DisplayName("연습문제 35: 덜 낸 대여를 찾는 규칙을 더한다")
    void underpaid() {
        Observation log = Observation.start("ex-35");
        // #region ex35
        String underpaid = """
                select r.rental_id, r.fee_krw - coalesce(sum(p.amount_krw), 0)
                from rental r
                left join payment_attempt p on p.tenant_id = r.tenant_id
                                           and p.rental_id = r.rental_id
                                           and p.pay_state = 'CAPTURED'
                where r.tenant_id = ? and r.ride_state = 'CLOSED'
                group by r.rental_id, r.fee_krw
                having coalesce(sum(p.amount_krw), 0) < r.fee_krw
                order by r.rental_id""";
        // #endregion
        List<String> rows = jdbc.query(underpaid, (rs, i) -> rs.getString(1) + " " + rs.getInt(2) + "원", "A");
        rows.forEach(log::line);
        log.save();
        assertThat(rows).containsExactly("R01 900원", "R04 300원", "R07 700원");
    }
}

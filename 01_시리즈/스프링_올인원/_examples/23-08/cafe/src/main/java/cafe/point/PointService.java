package cafe.point;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PointService {
    private final JdbcClient jdbc;

    public PointService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 낸 돈의 1%. 같은 주문으로 두 번 불러도 한 번만 쌓여요. */
    @Transactional
    public void earn(Long orderId, Long memberId, int paid) {
        jdbc.sql("insert into point_history (order_id, type, member_id, amount) values (?, 'EARN', ?, ?) on conflict do nothing")
                .params(orderId, memberId, paid / 100).update();
    }

    @Transactional
    public void cancel(Long orderId) {
        jdbc.sql("""
                insert into point_history (order_id, type, member_id, amount)
                select order_id, 'CANCEL', member_id, -amount from point_history where order_id = ? and type = 'EARN'
                on conflict do nothing""").param(orderId).update();
    }

    public int balance(Long memberId) {
        return jdbc.sql("select coalesce(sum(amount), 0) from point_history where member_id = ?")
                .param(memberId).query(Integer.class).single();
    }
}

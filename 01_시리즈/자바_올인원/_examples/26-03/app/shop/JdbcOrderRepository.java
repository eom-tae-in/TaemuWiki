package shop;

import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import mini.Annotations.Component;

/** DataSource가 꼭 필요한 저장소(진짜 SQL은 쓰지 않고 목록에 담아요). */
@Component
public class JdbcOrderRepository implements OrderRepository {
    private final DataSource dataSource;
    private final List<String> rows = new ArrayList<>();

    public JdbcOrderRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override public void save(String who, int total) { rows.add(who + ":" + total); }
    @Override public int count() { return rows.size(); }
    public DataSource dataSource() { return dataSource; }
}

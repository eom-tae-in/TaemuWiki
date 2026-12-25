package ch18;

import static kit.Kit.*;

import ch18.good.db.TableStore;
import ch18.good.domain.Rental;
import ch18.good.usecase.CloseRental;
import ch18.good.web.ReturnEndpoint;
import java.time.Instant;
import java.util.ArrayList;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** 한 요청이 지나간 차례를 부름마다 적어요. 구성 루트는 이 main이에요. */
public class CallOrder {
    public static void main(String[] args) {
        var db = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:ch18;DB_CLOSE_DELAY=-1")); db.execute("CREATE TABLE rental(id VARCHAR(9), at_ms BIGINT)"); db.execute("INSERT INTO rental VALUES('R1',NULL)");
        var seen = new ArrayList<String>();
        //#region root
        // 구성 루트: 바깥과 안을 모두 아는 단 한 곳
        CloseRental.Store table = new TableStore(db);
        var useCase = new CloseRental(watched(table, seen));
        var endpoint = new ReturnEndpoint(useCase);
        //#endregion
        seen.add("web이 usecase를 부름"); var answer = endpoint.put("R1", "2026-03-31T14:59:59.999Z"); seen.add("web이 응답 " + answer.getStatusCode().value() + "을 만듦");
        for (int i = 0; i < seen.size(); i++) say("%d. %s", i + 1, seen.get(i));
        // 같은 유스케이스를 야간 작업이 불러요
        say("야간 작업이 받은 답: %s (HTTP 없이)", useCase.close("R1", Instant.parse("2026-04-01T00:00:00Z")));
    }
    static CloseRental.Store watched(CloseRental.Store real, ArrayList<String> seen) {
        return new CloseRental.Store() {
            public Rental load(String id) { seen.add("usecase가 db를 부름(꺼내기)"); return real.load(id); }
            public void save(Rental r) { seen.add("usecase가 domain에 판단시킨 뒤 db를 부름(저장)"); real.save(r); }
        };
    }
}

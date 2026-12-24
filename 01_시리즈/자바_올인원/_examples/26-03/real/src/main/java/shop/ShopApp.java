package shop;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionExecution;
import org.springframework.transaction.TransactionExecutionListener;
import org.springframework.transaction.annotation.Transactional;

/** 미니 컨테이너의 쇼핑 앱을 진짜 스프링 부트로 옮긴 것 */
@SpringBootApplication
public class ShopApp { }

interface OrderService {
    int place(String who, int count);
    void importAll(String csv) throws IOException;
    void importStrict(String csv) throws IOException;
    void audit(String message);
}

@Service
class DefaultOrderService implements OrderService {
    final OrderRepository repository;
    final Notifier notifier;
    final int unitPrice;

    DefaultOrderService(OrderRepository repository, Notifier notifier, @Value("${shop.unit-price:1000}") int unitPrice) {
        this.repository = repository;
        this.notifier = notifier;
        this.unitPrice = unitPrice;
    }

    @Override @Transactional
    public int place(String who, int count) {
        repository.save(who, count);
        if (count <= 0) throw new IllegalArgumentException("수량");
        this.audit(who);                                  // 자기 호출: 프록시를 거치지 않아요
        return unitPrice * count;
    }

    @Override @Transactional
    public void importAll(String csv) throws IOException {
        repository.save("import", 1);
        if (csv.isBlank()) throw new IOException("빈 파일");
    }

    @Override @Transactional(rollbackFor = Exception.class)
    public void importStrict(String csv) throws IOException { importAll(csv); }

    @Override @Transactional
    public void audit(String message) { }
}

interface OrderRepository { void save(String who, int count); }

@Repository
class JdbcOrderRepository implements OrderRepository {
    final JdbcTemplate jdbc;

    JdbcOrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        jdbc.execute("CREATE TABLE IF NOT EXISTS orders (who VARCHAR(20), cnt INT)");
    }

    @Override public void save(String who, int count) { jdbc.update("INSERT INTO orders VALUES (?, ?)", who, count); }
}

interface Notifier { }
@Component class EmailNotifier implements Notifier { }
@Component @Primary class SmsNotifier implements Notifier { }

class Unused {
    static { System.out.println("Unused가 초기화됐어요"); }
}

/** 진짜 트랜잭션 관리자가 시작·커밋·롤백을 할 때마다 불러 줘요 (스프링 6.1부터) */
@Component
class TxLog implements TransactionExecutionListener {
    final List<String> log = new ArrayList<>();
    @Override public void afterBegin(TransactionExecution tx, Throwable t) { log.add("BEGIN " + tx.getTransactionName().replaceAll(".*\\.", "")); }
    @Override public void afterCommit(TransactionExecution tx, Throwable t) { log.add("COMMIT"); }
    @Override public void afterRollback(TransactionExecution tx, Throwable t) { log.add("ROLLBACK"); }
}

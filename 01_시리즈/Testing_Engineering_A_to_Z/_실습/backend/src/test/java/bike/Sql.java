package bike;

import org.hibernate.resource.jdbc.spi.StatementInspector;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** JPA가 DB로 보내는 SQL을 모아요. {@code @DataJpaTest(properties = Sql.ON)}으로 켜요. */
public class Sql implements StatementInspector {
    public static final String ON = "spring.jpa.properties.hibernate.session_factory.statement_inspector=bike.Sql";
    private static final List<String> SENT = new CopyOnWriteArrayList<>();

    @Override public String inspect(String sql) { SENT.add(sql); return sql; }

    /** 지난번에 물은 뒤로 보낸 SQL이에요. */
    public static List<String> since() { var copy = List.copyOf(SENT); SENT.clear(); return copy; }
    /** "INSERT approval"처럼 짧게 적어요. */
    public static String brief(List<String> sent) {
        if (sent.isEmpty()) return "없음";
        return String.join(", ", sent.stream().map(s -> {
            var w = s.replaceAll(".*? (from|into|update) (\\w+).*", "$2").split(" ");
            return s.substring(0, 6).toUpperCase() + " " + (s.startsWith("update") ? s.split(" ")[1] : w[w.length - 1]);
        }).toList());
    }
}

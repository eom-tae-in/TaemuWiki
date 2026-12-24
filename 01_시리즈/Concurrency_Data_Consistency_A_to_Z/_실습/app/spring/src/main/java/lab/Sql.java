package lab;

import java.util.*;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.*;

/** Hibernate가 DB에 보내는 SQL을 그대로 모아요. */
@Configuration
class Sql {
    static final List<String> SENT = Collections.synchronizedList(new ArrayList<>());
    @Bean HibernatePropertiesCustomizer collect() {
        return p -> p.put("hibernate.session_factory.statement_inspector", (StatementInspector) sql -> { SENT.add(sql); return sql; });
    }
    /** 별칭을 지우고 뒤쪽만 짧게 보여 줘요. */
    static String last(String start) {
        for (int i = SENT.size() - 1; i >= 0; i--) if (SENT.get(i).startsWith(start)) return SENT.get(i).replaceAll("\\b[a-z]+\\d_\\d\\.", "").replaceAll("\\b[a-z]+\\d_\\d\\b ?", "");
        return "(없음)";
    }
}

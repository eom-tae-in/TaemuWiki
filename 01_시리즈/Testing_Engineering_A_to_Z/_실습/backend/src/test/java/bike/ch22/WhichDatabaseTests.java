package bike.ch22;

import bike.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/** 테스트가 정말 어느 DB에 붙었는지 물어봐요. */
class WhichDatabaseTests {
    static abstract class Same {
        @Autowired DataSource db;

        // #region ask
        String product() throws SQLException {
            try (var c = db.getConnection()) {
                var m = c.getMetaData();
                return m.getDatabaseProductName() + " " + m.getDatabaseProductVersion();
            }
        }
        // #endregion
        void isMySql() throws SQLException {
            System.out.println("  연결된 DB: " + product().split(" \\(")[0]);
            assertThat(product()).startsWith("MySQL 8.4");
        }
    }

    // #region three
    @Nested @DataJpaTest(showSql = false, properties = "spring.datasource.url=jdbc:mysql://db.example/bike")
    class 주소만_적은_테스트 extends Same {
        @Test void MySQL에_붙었다() throws Exception { isMySql(); }
    }
    @Nested @DataJpaTest(showSql = false) @Import(MySqlConfig.class)
    class 컨테이너를_이어_준_테스트 extends Same {
        @Test void MySQL에_붙었다() throws Exception { isMySql(); }
    }
    // #endregion
}

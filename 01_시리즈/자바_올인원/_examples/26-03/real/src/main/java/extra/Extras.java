package extra;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/** shop 패키지 밖이라 스캔되지 않아요. 실험할 때만 골라서 더해요 */
public class Extras {
    @Configuration(proxyBeanMethods = false)
    public static class MyDataSource {
        @Bean DataSource myDataSource() { var ds = new org.h2.jdbcx.JdbcDataSource(); ds.setURL("jdbc:h2:mem:custom;DB_CLOSE_DELAY=-1"); return ds; }
    }

    @Component public static class Alpha { Alpha(Beta b) { } }
    @Component public static class Beta { Beta(Gamma g) { } }
    @Component public static class Gamma { Gamma(Alpha a) { } }

    @Component public static class FieldCycleA { @Autowired FieldCycleB b; }
    @Component public static class FieldCycleB { @Autowired FieldCycleA a; }

    @Component public static class EarlyUser {
        @Autowired DataSource dataSource;
        EarlyUser() { dataSource.toString(); }          // 생성자가 도는 동안 필드는 아직 null
    }

    @Configuration public static class Full {
        static int made;
        @Bean Object part() { made++; return new Object(); }
        @Bean Object a() { part(); part(); return "a"; }
        public static int made() { return made; }
    }

    @Configuration(proxyBeanMethods = false) public static class Lite {
        static int made;
        @Bean Object part() { made++; return new Object(); }
        @Bean Object a() { part(); part(); return "a"; }
        public static int made() { return made; }
    }
}

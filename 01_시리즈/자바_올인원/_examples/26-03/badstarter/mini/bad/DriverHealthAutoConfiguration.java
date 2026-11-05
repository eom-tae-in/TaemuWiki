package mini.bad;

import mini.Annotations.Bean;
import mini.Annotations.ConditionalOnClass;
import mini.Annotations.Configuration;

/** 잘못된 예: 조건을 메서드에만 달고, 반환 타입에 '없을 수도 있는 클래스'를 직접 썼어요. */
@Configuration
public class DriverHealthAutoConfiguration {
    @Bean
    @ConditionalOnClass("fakedb.Driver")
    public fakedb.Driver driverHealth() {
        return new fakedb.Driver();
    }
}

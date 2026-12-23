package cafe.common;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApiDocConfig {
    @Bean
    OpenAPI cafeApi() {
        return new OpenAPI().info(new Info().title("Spring Café API").version("v1")
                .description("메뉴를 보고 주문해요. 오류는 모두 application/problem+json이에요."));
    }
}

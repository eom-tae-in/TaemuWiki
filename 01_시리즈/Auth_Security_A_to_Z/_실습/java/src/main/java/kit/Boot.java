package kit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

/** 실험용 서버 하나. 스프링 부트의 자동 설정과 웹 보안, 메서드 보안을 켜요. */
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME)
@SpringBootConfiguration @EnableAutoConfiguration @EnableWebSecurity @EnableMethodSecurity
public @interface Boot { }

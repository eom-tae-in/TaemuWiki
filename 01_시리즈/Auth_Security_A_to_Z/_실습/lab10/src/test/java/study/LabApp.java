package study;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@SpringBootApplication
@EnableWebSecurity
@EnableMethodSecurity
class LabApp {
    static final String ISSUER = "https://auth.example.test";
    static final String API = "https://rental.example.test";
    static final String CLIENT = "ride-mobile";
    static final String CALLBACK = "https://client.example.test/callback";
    static final String WEB = "https://web.example.test";
}

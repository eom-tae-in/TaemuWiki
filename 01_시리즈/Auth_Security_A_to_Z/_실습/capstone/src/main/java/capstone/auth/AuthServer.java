package capstone.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 인가 서버. 회원, 외부 계정 연결, 로그인(기기), 서명 키를 맡아요. 대여는 몰라요. */
@SpringBootApplication
@EnableScheduling
public class AuthServer {
    public static void main(String[] args) { SpringApplication.run(AuthServer.class, args); }
}

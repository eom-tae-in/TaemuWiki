package pebble;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 공유 자전거를 빌려주는 가상의 돌멩이 서비스. 자전거 승인 하나를 끝까지 정확하게 처리해요. */
@SpringBootApplication
public class PebbleApplication {
    public static void main(String[] args) { SpringApplication.run(PebbleApplication.class, args); }
}

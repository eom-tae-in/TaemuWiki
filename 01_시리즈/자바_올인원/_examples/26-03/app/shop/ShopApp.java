package shop;

import mini.Boot;

/** 애플리케이션 시작점(@SpringBootApplication + SpringApplication.run 자리). 이 패키지 아래를 스캔해요. */
public class ShopApp {
    public static void main(String[] args) {
        Boot.run(ShopApp.class);
    }
}

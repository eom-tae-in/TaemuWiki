package shop;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.SpringVersion;

/** 20-01: 스프링 부트가 만든 중첩 JAR을 열어 보려고 만든 가장 작은 앱 */
@SpringBootApplication
public class App implements CommandLineRunner {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Override public void run(String... args) {
        System.out.println("내 클래스의 위치: " + App.class.getProtectionDomain().getCodeSource().getLocation());
        System.out.println("스프링의 위치:   " + SpringVersion.class.getProtectionDomain().getCodeSource().getLocation());
        System.out.println("내 클래스 로더:  " + App.class.getClassLoader().getClass().getName());
    }
}

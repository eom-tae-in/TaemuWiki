package lab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication @EnableScheduling
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    /** kill -9처럼 정리할 틈 없이 죽어요 */
    static void die(String when) { System.out.println("죽음: " + when); System.out.flush(); Runtime.getRuntime().halt(1); }
}

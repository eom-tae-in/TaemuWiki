package lab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) {
        SpringApplication.run(App.class, args);
    }

    @GetMapping("/bikes/{id}")
    String find(@PathVariable long id) {
        return "자전거 " + id + "번: 대여 가능\n";
    }

    @PostMapping("/orders")
    String order() {
        System.out.println("주문을 처리했어요");
        return "주문 완료\n";
    }
}

package lab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;

/** 자전거를 빌려주는 웹 앱이에요. 빌리면 Kafka에 알리고, 요금표는 Kafka를 안 써요. */
@SpringBootApplication
@RestController
public class Rent {
    final KafkaTemplate<String, String> kafka;
    Rent(KafkaTemplate<String, String> kafka) { this.kafka = kafka; }

    @PostMapping("/rent/{bike}")
    String rent(@PathVariable String bike) throws Exception {
        Thread.sleep(10);                                     // DB에 적는 시간이라고 쳐요
        try { kafka.send("rentals", bike, "x".repeat(2000)); }   // 결과를 기다리지 않아요
        catch (KafkaException e) { }                             // 상자가 꽉 차면 여기로 와요. 실제로는 DB에 적어 두고 나중에 보내요
        return "빌렸어요";
    }

    @GetMapping("/price")
    String price() { return "30분에 1,000원"; }

    static void main(String[] args) { SpringApplication.run(Rent.class, args); }
}

package capstone.rental;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 대여 서비스. 토큰은 읽기만 하고, 소속과 소유는 자기 DB에서 물어봐요. */
@SpringBootApplication
@EnableScheduling
public class RentalService {
    public static void main(String[] args) { SpringApplication.run(RentalService.class, args); }
}

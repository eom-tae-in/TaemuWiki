package ride;

import kit.Boot;
import org.springframework.context.annotation.Import;

/** 이 책의 대여 서비스. 규칙은 기준 코드(lab10)와 같고, 진짜 포트에서 돌아요. */
@Boot
@Import({Store.class, Keys.class, Rentals.class, RentalApi.class, Issuer.class, ApiDoor.class, PortalDoor.class})
public class Ride {
    public static final String ISSUER = "https://auth.example.test";
    public static final String API = "https://rental.example.test";
    public static final String WEB = "https://web.example.test";
    public static final String CLIENT = "ride-mobile";
    public static final String CALLBACK = "https://client.example.test/callback";
    public static final String READ = "rental.read", RETURN = "rental.return";
}

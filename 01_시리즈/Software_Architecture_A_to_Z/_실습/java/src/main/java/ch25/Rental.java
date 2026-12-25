package ch25;

import jakarta.persistence.*;
import java.time.Instant;

//#region entity
/** 표와 짝을 이루는 클래스. 표에 있는 것은 모두 여기에도 있어요. */
@Entity @Table(name = "rental")
public class Rental {
    @Id public String id;
    public String riderName;
    public Instant closedAt;
    public String staffMemo;                      // 직원만 보는 메모
    @ManyToOne(fetch = FetchType.LAZY) public Bike bike;
}
//#endregion

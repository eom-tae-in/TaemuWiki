package ch25;

import jakarta.persistence.*;
import java.time.Instant;

/** 속의 이름만 returnedAt으로 바꾼 엔티티. 표는 그대로예요. */
@Entity(name = "RentalV2") @Table(name = "rental")
public class RentalV2 {
    @Id public String id;
    @Column(name = "closedAt") public Instant returnedAt;
}

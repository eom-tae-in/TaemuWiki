package ch25;

import jakarta.persistence.*;

@Entity @Table(name = "bike")
public class Bike {
    @Id public String id;
    public String lockSecret;                     // 잠금장치 비밀값
    public String getId() { return id; }
    public String getLockSecret() { return lockSecret; }
}

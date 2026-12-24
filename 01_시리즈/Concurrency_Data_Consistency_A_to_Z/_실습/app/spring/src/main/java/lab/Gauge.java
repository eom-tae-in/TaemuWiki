package lab;

import jakarta.persistence.*;

/** 18장의 비교 실험에서 여러 요청이 함께 올리는 숫자예요. */
@Entity @Table(name = "gauge")
class Gauge {
    @Id int id;
    int amount;
    @Version @Column(name = "version_no") int version;
}

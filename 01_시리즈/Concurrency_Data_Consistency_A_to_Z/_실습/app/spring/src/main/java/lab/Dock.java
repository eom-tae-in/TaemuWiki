package lab;

import jakarta.persistence.*;

/** 대여소에 남은 자전거 수. 17장에서 "읽고, 줄이고, 저장하기"를 시험하는 엔티티예요. */
@Entity @Table(name = "dock")
class Dock {
    @Id int id;
    int bikes;
    protected Dock() { }
    void takeOne() { bikes = bikes - 1; }
}

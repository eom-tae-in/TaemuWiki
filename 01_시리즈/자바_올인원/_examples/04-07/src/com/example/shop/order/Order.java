package com.example.shop.order;                 // 이 파일의 클래스는 com.example.shop.order 패키지 소속

import java.util.ArrayList;                      // 단일 타입 import
import java.util.List;
import static com.example.shop.util.Money.won;   // static import: 클래스 이름 없이 won(...)

public class Order {
    private final List<String> items = new ArrayList<>();
    private long total;

    public Order add(String item, long price) {
        items.add(item);
        total += price;
        return this;
    }
    public String summary() { return items + " 합계 " + won(total); }
}

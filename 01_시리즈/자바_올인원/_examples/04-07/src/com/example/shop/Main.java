package com.example.shop;

import com.example.shop.order.Order;             // 다른 패키지의 public 클래스

public class Main {
    public static void main(String[] args) {
        Order o = new Order().add("키보드", 89_000).add("마우스", 35_000);
        System.out.println(o.summary());
        java.util.Date utilDate = new java.util.Date(0);     // FQCN으로 직접
        java.sql.Date sqlDate = new java.sql.Date(0);        // 이름이 같은 두 Date를 함께
        System.out.println(utilDate.getClass().getName() + " / " + sqlDate.getClass().getName());
    }
}

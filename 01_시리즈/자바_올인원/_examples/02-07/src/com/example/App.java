package com.example;

// 02-07 실습 — 두 클래스로 된 작은 프로그램 (App이 Greeter를 써요)
public class App {
    public static void main(String[] args) {
        Greeter greeter = new Greeter("자바");
        System.out.println(greeter.greet());
    }
}

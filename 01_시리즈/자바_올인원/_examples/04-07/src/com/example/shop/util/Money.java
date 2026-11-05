package com.example.shop.util;

public final class Money {
    private Money() {}
    public static String won(long amount) { return String.format("%,d원", amount); }
}

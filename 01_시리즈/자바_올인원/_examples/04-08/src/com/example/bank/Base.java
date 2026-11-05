package com.example.bank;

public class Base {
    public    int pub  = 1;
    protected int prot = 2;
              int pkg  = 3;     // (아무것도 안 씀) = 패키지 전용
    private   int priv = 4;

    public boolean samePriv(Base other) {
        return this.priv == other.priv;      // 같은 클래스면 "다른 객체"의 private도 OK
    }
}

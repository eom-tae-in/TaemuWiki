package com.example.other;

import com.example.bank.Base;

class Stranger {
    void test(Base b) {
        int a = b.pub;             // OK
        // int c = b.prot;         // 오류 — 상속도 아니고 패키지도 다름
    }
}

package com.example.other;

import com.example.bank.Base;

public class Sub extends Base {
    void test(Base other, Sub sameKind) {
        int a = pub;               // OK
        int b = prot;              // OK — 상속받은 내 몫
        int c = sameKind.prot;     // OK — Sub 타입을 통해
        // int d = other.prot;     // 오류 — Base 타입 변수로는 다른 패키지에서 못 봄
        // int e = pkg;            // 오류 — 패키지 전용
    }
}

package com.example.bank;

class SamePackage {
    void test(Base b) {
        int a = b.pub;      // OK
        int c = b.prot;     // OK — protected는 같은 패키지에도 열려 있음
        int d = b.pkg;      // OK
        // int e = b.priv;  // 오류: priv has private access in Base
    }
}

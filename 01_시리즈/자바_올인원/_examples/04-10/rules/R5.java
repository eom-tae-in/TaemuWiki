class P { int size() { return 0; } }
class C extends P { long size() { return 0; } }           // 반환 타입이 하위 타입이 아님

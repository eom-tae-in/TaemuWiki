class P { void run(int times) {} }
class C extends P { @Override void run(long times) {} }   // 매개변수 타입이 다름 → 재정의 아님

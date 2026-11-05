// 패턴 변수를 가진 패턴 여러 개를 한 case에 묶을 수 없어요 → 이름 없는 변수 _ 로는 가능 (JDK 22+)
class R7 {
    sealed interface S permits A, B, C {}
    record A(int v) implements S {}
    record B(int v) implements S {}
    record C(int v) implements S {}
    String bad(S s)  { return switch (s) { case A a, B b -> "A 또는 B"; case C c -> "C"; }; }
    String good(S s) { return switch (s) { case A _, B _ -> "A 또는 B"; case C c -> "C"; }; }
}

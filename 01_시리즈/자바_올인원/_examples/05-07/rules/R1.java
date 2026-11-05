// 중첩 패턴의 완전성: 조합 하나가 빠지면 컴파일 오류
class R1 {
    sealed interface Bit permits One, Zero {}
    record One() implements Bit {}
    record Zero() implements Bit {}
    record Pair(Bit a, Bit b) {}

    static int xor(Pair p) {
        return switch (p) {
            case Pair(One a, One b)   -> 0;
            case Pair(One a, Zero b)  -> 1;
            case Pair(Zero a, One b)  -> 1;
            // Pair(Zero, Zero)가 빠짐
        };
    }
}

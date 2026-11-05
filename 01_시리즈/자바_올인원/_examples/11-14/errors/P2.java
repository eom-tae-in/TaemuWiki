import java.util.stream.*;
// P2: max()는 OptionalInt — int에 바로 못 담아요
class P2 {
    int f(int[] xs) {
        int max = IntStream.of(xs).max();
        return max;
    }
}

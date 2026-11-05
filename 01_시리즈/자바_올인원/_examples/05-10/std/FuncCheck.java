// @FunctionalInterface: 추상 메서드가 정확히 하나인지 컴파일러가 확인
@FunctionalInterface
interface Converter {
    int convert(String s);
    int reverse(int i);          // 두 번째 추상 메서드 → 오류
}

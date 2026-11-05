// 상수의 타입은 선택 값의 타입과 같아야 해요 (long switch에 int 상수 1은 안 됨)
class R3 {
    String t(long v) {
        return switch (v) {
            case 1 -> "하나";
            default -> "기타";
        };
    }
}

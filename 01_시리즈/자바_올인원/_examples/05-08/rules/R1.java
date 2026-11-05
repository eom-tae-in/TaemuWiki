// long switch도 완전해야 해요: 상수만으로는 모든 long을 덮을 수 없으니 default나 무조건 패턴 필요
class R1 {
    String t(long v) {
        return switch (v) {
            case 0L -> "영";
            case 1L -> "일";
        };
    }
}

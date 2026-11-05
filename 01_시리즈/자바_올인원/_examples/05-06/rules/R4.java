// 패턴을 쓰는 switch "문"은 완전해야 해요 (옛 switch 문과 다름)
class R4 {
    void t(Object o) {
        switch (o) {
            case String s  -> System.out.println("문자열");
            case Integer i -> System.out.println("정수");
        }
    }
}

// 콜론(:) 문법에서 패턴 case로 흘러 들어갈 수 없어요 (패턴 변수가 안 만들어지니까)
class R6 {
    void t(Object o) {
        switch (o) {
            case String s:
                System.out.println("문자열");
            case Integer i:
                System.out.println("정수 " + i);
                break;
            default:
                break;
        }
    }
}

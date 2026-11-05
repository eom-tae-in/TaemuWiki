interface Ident { <T> T id(T t); }
class F3_GenericMethod {
    static <T> T same(T t) { return t; }
    Ident byRef = F3_GenericMethod::same;   // 메서드 참조는 OK
    Ident byLambda = t -> t;                // 람다는 오류
}

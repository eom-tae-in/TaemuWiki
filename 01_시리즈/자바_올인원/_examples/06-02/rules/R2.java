// 제네릭 클래스는 Throwable을 상속할 수 없어요 (catch가 타입 인자를 구별할 수 없으니)
class R2<T> extends Exception {}

public class StaticT<T> {
    static T shared;                       // ❌ 정적 필드는 T를 쓸 수 없다
    static T make() { return null; }       // ❌ 정적 메서드도
}

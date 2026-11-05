// 비교: 닫히지 않은 인터페이스에서 final 아닌 클래스로의 캐스트는 컴파일돼요
interface Open {}
class Plain {}
sealed interface Closed permits Impl {}
final class Impl implements Closed {}
class R6 {
    Plain a(Open o)  { return (Plain) o; }   // 컴파일 OK: Plain의 자식이 Open를 구현할 수도 있으니
    Plain b(Closed c) { return (Plain) c; }   // 오류: Closed는 Impl뿐이고 Impl은 Plain이 아님
}

// permits 목록에 없는 클래스가 구현하려 하면?
sealed interface Vehicle permits Car {}
final class Car implements Vehicle {}
final class Bike implements Vehicle {}

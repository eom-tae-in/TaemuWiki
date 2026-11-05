// permits에 적어 놓고 실제로는 상속하지 않으면?
sealed interface Fruit permits Apple {}
final class Apple {}

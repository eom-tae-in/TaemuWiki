// permits를 생략하면? 같은 파일 안의 자식들로 자동 추론 / 자식이 하나도 없으면 오류
sealed interface Inferred {}
final class A implements Inferred {}
final class B implements Inferred {}
sealed interface Lonely {}

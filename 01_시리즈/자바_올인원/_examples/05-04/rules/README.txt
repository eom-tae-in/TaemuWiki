sealed 규칙 위반 모음 — 하나씩 컴파일해 보세요:  for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  허락된 자식이 수식어를 안 고름      → sealed, non-sealed or final modifiers expected
R2  permits 목록에 없는 클래스가 구현   → class is not allowed to extend sealed class: Vehicle (as it is not listed in its 'permits' clause)
R3  permits에 적었는데 실제로는 안 상속 → invalid permits clause (class Apple must extend sealed interface)
R4  지역 클래스 / 익명 클래스 / 람다     → local classes must not extend sealed classes
                                        → anonymous classes must not extend sealed classes
                                        → incompatible types: Task is not a functional interface
R5  sealed 덕분에 불가능한 캐스트 발견  → incompatible types: Closed cannot be converted to Plain  (열린 Open → Plain 캐스트는 통과)
R6  permits 생략 = 같은 파일에서 추론   → Inferred는 OK, 자식이 없는 Lonely는 sealed class must have subclasses

pkgtest/  이름 없는 모듈에서 다른 패키지의 자식을 허락하려 하면
          (cd pkgtest && javac -d /tmp/y a/Base.java b/Impl.java)
          → class Base in unnamed module cannot extend a sealed class in a different package

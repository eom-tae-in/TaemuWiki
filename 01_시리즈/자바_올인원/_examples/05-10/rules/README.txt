어노테이션 정의·사용 규칙 위반 모음 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  요소 타입이 Object                    → invalid type for annotation interface element
R2  기본값 null                           → element value must be a constant expression
R3  @Target(METHOD)를 클래스에            → annotation interface not applicable to this kind of declaration
R4  기본값 없는 요소를 생략               → annotation @Owner is missing a default value for the element 'team'
R5  value가 아닌 요소를 이름 없이         → cannot find symbol (value()가 없으니) + missing a default value for the element 'name'
    @Repeatable 없이 두 번                → Label is not a repeatable annotation interface
R6  상수가 아닌 값                        → element value must be a constant expression

../std/ 의 표준 어노테이션 실습:
  java std/OverrideBug.java                          @Override 없는 equals(Point) 오버로딩 버그
  javac -d /tmp/x std/OverrideCatch.java              → method does not override or implement a method from a supertype
  javac -d /tmp/x std/FuncCheck.java                  → Unexpected @FunctionalInterface annotation (multiple non-overriding abstract methods ...)
  javac -d /tmp/x std/SafeVarargsCheck.java           → Invalid SafeVarargs annotation. Instance method <T>notOk(T...) is neither final nor private.
  javac -d /tmp/x std/Api.java std/UseApi.java        → [removal] 경고만 + "uses or overrides a deprecated API" Note
  javac -Xlint:deprecation -d /tmp/x std/Api.java std/UseApi.java  → [deprecation] 경고까지

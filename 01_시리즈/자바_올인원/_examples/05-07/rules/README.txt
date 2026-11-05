레코드 패턴·이름 없는 변수 규칙 모음 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  중첩 패턴 조합 하나가 빠짐 (Pair(Zero, Zero))   → the switch expression does not cover all possible input values
    고치기: case Pair(Zero a, Zero b) -> 0;  또는  case Pair(Zero _, _) 처럼 묶기
R2  컴포넌트 개수가 다름                            → incorrect number of nested patterns
R3  컴포넌트 타입과 안 맞는 패턴                    → incompatible types: int cannot be converted to String
R4  _ 를 읽으려 함                                  → underscore not allowed here
R5  향상된 for의 레코드 패턴 (JDK 20 Preview, 21에서 제거) → 문법 오류 (')' or ',' expected)
R6  이름 붙은 레코드 패턴 Point(...) p (JDK 19 Preview, 20에서 제거) → 문법 오류 ('.class' expected)
R7  int 컴포넌트에 long / Integer 패턴              → primitive patterns are a preview feature and are disabled by default.
    (기본형 패턴 Preview → 05-08)

javac --release 21 ../Unnamed.java                  → unnamed variables are not supported in -source 21  (정식은 22)

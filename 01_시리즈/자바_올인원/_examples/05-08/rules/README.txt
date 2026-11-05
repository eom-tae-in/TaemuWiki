기본형 패턴 규칙 모음 (Preview) — 모두 --enable-preview --release 25 로 컴파일
  for f in R*.java; do echo "== $f"; javac --enable-preview --release 25 -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  long switch를 상수만으로        → the switch expression does not cover all possible input values
R2  case int i 뒤의 case 1          → this case label is dominated by a preceding case label
R3  long switch에 int 상수 1        → constant label of type int is not compatible with switch selector type long
R4  ok : byte → short → int 순서     → OK
    bad: short 뒤의 byte             → this case label is dominated by a preceding case label

preview 없이 컴파일하면:
  javac -d /tmp/x ../PrimitivePatterns.java
  → primitive patterns are a preview feature and are disabled by default.

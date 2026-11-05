switch 패턴 매칭 규칙 위반 모음 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  넓은 패턴(CharSequence) 뒤의 좁은 패턴(String)  → this case label is dominated by a preceding case label
R2  가드 없는 String 뒤의 가드 있는 String          → this case label is dominated by a preceding case label
R3  a: 가드 있는 패턴 뒤의 상수 1 → OK
    b: 가드 없는 Integer i 뒤의 상수 1              → this case label is dominated by a preceding case label
R4  패턴을 쓰는 switch 문이 완전하지 않음           → the switch statement does not cover all possible input values
R5  case Object x 와 default를 함께                 → switch has both an unconditional pattern and a default label
R6  콜론 문법에서 패턴 case로 흘러 들어감           → illegal fall-through to a pattern
R7  case A a, B b (패턴 변수 있는 패턴 묶기)        → illegal fall-through from a pattern
    case A _, B _ (이름 없는 변수)                  → OK (JDK 22+)
R8  가드에서 effectively final 아닌 지역 변수       → local variables referenced from a guard must be final or effectively final
R9  a: when false                                   → this case label has a guard that is a constant expression with value 'false'
    b: default 뒤에 패턴                            → this case label is dominated by a preceding case label

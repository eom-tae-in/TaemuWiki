instanceof 패턴 규칙 위반 모음 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  || 오른쪽에서 패턴 변수 사용              → cannot find symbol
R2  검사가 거짓인 else 쪽에서 사용            → cannot find symbol
R3  절대 성공할 수 없는 검사 (Integer→String) → incompatible types: Integer cannot be converted to String
R4  Object → List<String> (타입 소거)         → Object cannot be safely cast to List<String>
R5  부정 검사 뒤 return 없이 if 밖에서 사용   → cannot find symbol
R6  같은 이름의 지역 변수가 이미 있음         → variable s is already defined in method test(Object)
R7  항상 참인 패턴 (String → CharSequence)    → JDK 21+ 에서는 OK
    javac --release 20 R7.java                → unconditional patterns in instanceof are not supported in -source 20

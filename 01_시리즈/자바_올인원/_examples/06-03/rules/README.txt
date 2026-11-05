try-catch-finally 컴파일 규칙 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  try 안에서 선언한 변수를 finally에서 사용  → cannot find symbol (symbol: variable r)
R2  catch도 finally도 없는 try                → 'try' without 'catch', 'finally' or resource declarations
R3  try가 항상 return하는데 그 뒤에 코드       → unreachable statement

../Traps.java 를 -Xlint:finally 로 컴파일하면 (@SuppressWarnings("finally")를 지운 경우)
  → warning: [finally] finally clause cannot complete normally   (기본 설정에서는 경고 없음)

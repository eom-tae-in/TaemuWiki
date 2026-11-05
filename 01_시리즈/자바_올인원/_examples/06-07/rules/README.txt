multi-catch와 정밀한 재던지기 규칙 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  대안끼리 상속 관계 (FileNotFoundException | IOException) → Alternatives in a multi-catch statement cannot be related by subclassing
R2  multi-catch 변수에 대입                                  → multi-catch parameter e may not be assigned
R3  한쪽 타입에만 있는 메서드(getSQLState) 호출               → cannot find symbol (e의 타입은 공통 부모 Exception)
R4  catch (Exception e) 변수에 재대입 후 throw e             → unreported exception Exception; must be caught or declared to be thrown
R5  catch (Exception e) { throw e; } + throws IOException    → (오류 없음: 정밀한 재던지기, JDK 7+)

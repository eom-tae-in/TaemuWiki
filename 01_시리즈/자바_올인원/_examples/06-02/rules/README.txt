Throwable 계층 관련 컴파일 규칙 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  Throwable이 아닌 값을 throw              → incompatible types: String cannot be converted to Throwable
R2  제네릭 클래스가 Exception 상속           → a generic class may not extend java.lang.Throwable
R3  부모 catch(IOException) 뒤에 자식 catch  → exception FileNotFoundException has already been caught
R4  try 안에서 날 수 없는 checked 예외 catch  → exception IOException is never thrown in body of corresponding try statement
R5  unchecked 예외·Exception은 그래도 OK      → (오류 없음)

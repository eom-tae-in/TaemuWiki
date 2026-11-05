checked 예외 규칙 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  checked 예외를 잡지도 선언하지도 않음      → unreported exception IOException; must be caught or declared to be thrown
R2  람다(Function) 안에서 checked 예외           → unreported exception IOException; must be caught or declared to be thrown
R3  재정의 메서드가 더 넓은 checked 예외 선언    → load() in Child cannot override load() in Parent
                                                   overridden method does not throw IOException
R4  unchecked 예외는 자유                        → (오류 없음)
R5  던질 수 없다고 "알려진" checked 예외 catch    → exception IOException is never thrown in body of corresponding try statement

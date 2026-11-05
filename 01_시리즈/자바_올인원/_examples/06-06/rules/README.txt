try-with-resources 규칙 — for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
(JDK 25 javac 메시지)

R1  AutoCloseable이 아닌 자원                → incompatible types: try-with-resources not applicable to variable type
R2  자원 변수에 다시 대입                    → auto-closeable resource r may not be assigned
R3  effectively final이 아닌 바깥 변수(9+)    → variable r used as a try-with-resources resource neither final nor effectively final
R4  close()가 throws Exception인 자원         → unreported exception Exception; must be caught or declared to be thrown
                                                exception thrown from implicit call to close() on resource variable 'r'

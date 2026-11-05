06-14 Error 들여다보기 — 실습 순서

javac -d out Oom.java Stack.java InitFail.java

[1] OutOfMemoryError의 여러 얼굴
java -Xmx64m -cp out Oom heap                       # Java heap space
java -Xmx64m -cp out Oom array                      # Requested array size exceeds VM limit
java -XX:MaxMetaspaceSize=32m -cp out Oom meta      # Metaspace
java -XX:MaxDirectMemorySize=16m -cp out Oom direct # Cannot reserve ... direct buffer memory
java -Xmx64m -cp out Oom recover                    # 잡고, 놓고, 다시 할당
java -Xmx64m -XX:+ExitOnOutOfMemoryError -cp out Oom recover ; echo $?   # catch가 소용없음(종료 코드 3)
java -Xmx16m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=dumps/ -cp out Oom heap

[2] StackOverflowError
java -cp out Stack
java -Xss256k -cp out Stack
java -Xss4m -cp out Stack
java -Xint -cp out Stack           # 인터프리터 프레임은 더 커서 깊이가 줄어요

[3] 정적 초기화 실패
java -cp out InitFail

[4] 링크 오류 (linkage/)
cd linkage
javac -d v1out v1/Price.java
javac -d v2out v2/Price.java
javac -cp v1out -d appout App.java
java -cp appout:v1out App          # 정상
java -cp appout App                # NoClassDefFoundError: Price (Caused by: ClassNotFoundException)
java -cp appout:v2out App          # NoSuchMethodError: 'java.lang.String Price.format(int)'
# 더 낮은 JDK(예: 21)가 있다면:
/path/to/jdk21/bin/java -cp appout:v1out App    # UnsupportedClassVersionError (69.0 vs 65.0)
(Windows는 ':' 대신 ';')

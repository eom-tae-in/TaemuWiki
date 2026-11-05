04-07 import 실험 — 각 파일을 javac -d /tmp/x 파일명.java 로 컴파일해 보세요.
A1: 같은 단순 이름 Date를 두 번 단일 import → 오류
A2: java.util.* 와 java.awt.* 둘 다 → List가 모호 → 오류
A3: A2 + import java.util.List; → 단일 타입 import가 이겨서 성공
M2: import module java.base; + import module java.desktop; → List 모호 → 오류 (JDK 25)
M3: M2 + import java.util.List; → 성공
M4: import module java.desktop; + import java.util.*; → 와일드카드가 모듈 import를 가려 java.util.List (java M4.java)
subpackage/: com.example 과 com.example.shop 은 서로 "다른" 패키지 → package-private 접근 불가

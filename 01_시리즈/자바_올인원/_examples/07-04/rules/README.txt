유니코드 이스케이프는 컴파일의 가장 첫 단계에서 바뀌어요(JLS §3.3).

javac rules/UnicodeEscape.java   → error: illegal line end in character literal
java rules/CommentTrick.java     → "잔액: 0" — 주석 안의 \u000a가 줄바꿈이 되어, 뒤의 코드가 주석 밖으로 나와요

교훈: 줄바꿈 문자는 '\n', 이스케이프 시퀀스를 쓰세요. 소스에 \u 이스케이프를 쓸 이유는 거의 없어요.

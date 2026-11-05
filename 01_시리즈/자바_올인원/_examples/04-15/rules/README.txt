04-15 final 규칙 위반 — 하나씩 javac -d /tmp/x E1.java 처럼 컴파일
E1: 람다에서 바뀌는 지역 변수 캡처 → must be final or effectively final
E2: 어떤 경로에서 final 필드를 안 채움 → might not have been initialized
E3: final 필드 재대입 → cannot assign a value to final variable
E4: 생성자에서 두 번 대입 → might already have been assigned
E5: final 매개변수 재대입 → final parameter p may not be assigned
E6: for 반복 변수 i(계속 바뀜)를 람다가 캡처 → must be final or effectively final

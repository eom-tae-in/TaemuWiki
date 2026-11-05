05-03 record의 제약 — 하나씩 javac -d /tmp/x R1.java 처럼 컴파일
R1: 인스턴스 필드 추가 → field declaration must be static
R2: extends 불가 → '{' expected (문법 자체가 없음, 부모는 항상 java.lang.Record)
R3: 표준이 아닌 생성자가 위임 안 함 → constructor is not canonical, so it must invoke another constructor
R4: 간결 생성자에서 this.x 대입 → cannot assign a value to final variable x
R5: 지역 record는 암묵적 static → 바깥 지역 변수 캡처 불가
R6: 접근자가 public이 아님 → invalid accessor method in record

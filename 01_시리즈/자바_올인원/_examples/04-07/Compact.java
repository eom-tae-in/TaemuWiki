// 04-07 실습 — 간결한 소스 파일은 java.base 모듈을 자동 import (JDK 25): java Compact.java
void main() {
    List<String> xs = List.of("자바", "25");     // import 없이 List
    IO.println(xs + " " + LocalDate.of(2025, 9, 16).getDayOfWeek());
}

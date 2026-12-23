package shop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** JUnit 4의 인자 순서(메시지, 기대, 실제)를 import만 바꿔 옮긴 테스트. */
class MigrationTests {
    @Test void 이름이_맞는데_실패() { assertEquals("사용자 이름이 다름", "kim", "kim"); }
    @Test void 이름이_틀린데_통과() { assertEquals("kim", "kim", "park"); }     // 옛 뜻: 메시지 "kim", 기대 "kim", 실제 "park"
}

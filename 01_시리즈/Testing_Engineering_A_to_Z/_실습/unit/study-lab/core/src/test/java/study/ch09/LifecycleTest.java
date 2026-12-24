package study.ch09;

import org.junit.jupiter.api.*;

/** JUnit이 준비와 정리를 부르는 차례를 그대로 적어요. 검증이 아니라 관찰용이에요. */
@TestMethodOrder(MethodOrderer.MethodName.class)
class LifecycleTest {
    // #region life
    static int made;
    final int me = ++made;                       // 객체가 만들어질 때마다 1씩 커져요

    @BeforeAll  static void once()  { say("BeforeAll   서버처럼 비싼 것을 한 번 켜요"); }
    @BeforeEach void fresh()        { say("  BeforeEach  객체 " + me); }
    @AfterEach  void clean()        { say("  AfterEach   객체 " + me); }
    @AfterAll   static void close() { say("AfterAll    켠 것을 한 번 꺼요"); }

    @Test void a() { say("    테스트 a   객체 " + me); }
    @Test void b() { say("    테스트 b   객체 " + me); }

    @Nested class 안쪽_묶음 {
        @BeforeEach void more() { say("  BeforeEach  안쪽 준비. 바깥 준비가 끝난 뒤예요"); }
        @Test void c() { say("    테스트 c   객체 " + me); }
    }
    // #endregion

    static void say(String line) { System.out.println(line); }
}

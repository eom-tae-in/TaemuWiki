package shop;

import org.junit.jupiter.api.*;

/** 생명주기: 어떤 순서로, 몇 번째 인스턴스에서 불리나. */
class LifecycleTests {
    static void log(String s) { System.out.println("    " + s); }

    @TestMethodOrder(MethodOrderer.MethodName.class)
    static class PerMethod {
        static int created; final int no = ++created; int count;
        @BeforeAll static void beforeAll() { log("@BeforeAll"); }
        @BeforeEach void beforeEach() { log("  @BeforeEach  인스턴스 #" + no); }
        @Test void a() { log("    a()          인스턴스 #" + no + ", count=" + ++count); }
        @Test void b() { log("    b()          인스턴스 #" + no + ", count=" + ++count); }
        @AfterEach void afterEach() { log("  @AfterEach   인스턴스 #" + no); }
        @AfterAll static void afterAll() { log("@AfterAll"); }

        @Nested class Inner {
            @BeforeEach void innerBefore() { log("    안쪽 @BeforeEach"); }
            @Test void c() { log("      c()"); }
            @AfterEach void innerAfter() { log("    안쪽 @AfterEach"); }
        }
    }

    @TestInstance(TestInstance.Lifecycle.PER_CLASS) @TestMethodOrder(MethodOrderer.MethodName.class)
    static class PerClass {
        static int created; final int no = ++created; int count;
        @BeforeAll void beforeAll() { log("@BeforeAll (static 아님) 인스턴스 #" + no); }
        @Test void a() { log("  a() 인스턴스 #" + no + ", count=" + ++count); }
        @Test void b() { log("  b() 인스턴스 #" + no + ", count=" + ++count); }
    }
}

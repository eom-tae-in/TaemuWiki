import org.junit.*;
import org.junit.runner.*;
import org.junit.runners.MethodSorters;

import static org.junit.Assert.*;

// 실행: java -cp "junit-4.13.2.jar:hamcrest-core-1.3.jar" Quiz.java
public class Quiz {
    static StringBuilder log = new StringBuilder();

    @FixMethodOrder(MethodSorters.NAME_ASCENDING)
    public static class LifeTest {
        static int shared = 0;
        int mine = 0;

        @BeforeClass public static void beforeAll() { log.append("BC "); }
        @AfterClass public static void afterAll() { log.append("AC"); }
        @Before public void before() { shared++; mine++; log.append("B" + shared + mine + " "); }
        @After public void after() { log.append("A "); }

        @Test public void t1() { log.append("t1 "); }
        @Test public void t2() { log.append("t2 "); assertEquals(2, mine); log.append("t2끝 "); }
        @Test public void t3() { log.append("t3 "); }
    }

    public static void main(String[] args) {
        Result r = JUnitCore.runClasses(LifeTest.class);
        System.out.println(log);
        System.out.println(r.getRunCount() + " " + r.getFailureCount() + " " + r.getFailures().get(0).getMessage());
    }
}

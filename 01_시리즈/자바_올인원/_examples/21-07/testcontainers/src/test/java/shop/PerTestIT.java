package shop;

import org.junit.jupiter.api.*;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

// static을 빼면: 테스트마다 컨테이너를 새로 띄운다
@Testcontainers
class PerTestIT {
    @Container final PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");
    @Test void a() { System.out.println("   컨테이너 #" + Seen.number(pg.getContainerId())); }
    @Test void b() { System.out.println("   컨테이너 #" + Seen.number(pg.getContainerId())); }
    @Test void c() { System.out.println("   컨테이너 #" + Seen.number(pg.getContainerId())); }
}
